package com.retailviya.insights;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/**
 * Figures from orders and stock recorded here. Advice comes from fixed rules and says which figure triggered it.
 * Sales made at the counter and never entered are not known, so they are not in any figure.
 */
@RestController
@RequestMapping("/api/v1/insights")
class InsightsController {
    /** A forecast is only offered once there is this much to go on. */
    static final int FORECAST_WINDOW_DAYS = 28;
    static final int MIN_SELLING_DAYS = 3;
    static final int MIN_HISTORY_DAYS = 14;

    private static final String SOLD = """
            from shop_order o join order_line l on l.order_id = o.id join tenant t on t.id = o.tenant_id
            where o.status in ('CONFIRMED','FULFILLED') and o.created_at >= now() - make_interval(days => ?)""";

    private final JdbcClient db;
    private final TenantTx tx;

    InsightsController(JdbcClient db, TenantTx tx) {
        this.db = db;
        this.tx = tx;
    }

    @GetMapping
    Map<String, Object> insights(@AuthenticationPrincipal CurrentUser me, @RequestParam(defaultValue = "30") int days) {
        me.require(Permission.MANAGE_TASKS);
        int period = Math.clamp(days, 1, 365);
        return tx.run(me.tenantId(), () -> {
            var out = new LinkedHashMap<String, Object>();
            out.put("days", period);
            out.put("totals", db.sql("select count(distinct o.id) as orders, coalesce(sum(l.quantity), 0) as units, "
                    + "coalesce(sum(l.quantity * l.price), 0) as revenue " + SOLD).param(period).query().singleRow());
            out.put("byDay", db.sql("select cast(o.created_at at time zone t.time_zone as date)::text as day, "
                    + "sum(l.quantity * l.price) as revenue " + SOLD + " group by 1 order by 1").param(period).query().listOfRows());
            out.put("byChannel", db.sql("select o.channel, sum(l.quantity * l.price) as revenue " + SOLD
                    + " group by 1 order by 2 desc").param(period).query().listOfRows());
            out.put("topProducts", db.sql("select l.product_id as id, max(l.title) as title, sum(l.quantity) as units, "
                    + "sum(l.quantity * l.price) as revenue " + SOLD + " group by 1 order by 3 desc limit 10")
                    .param(period).query().listOfRows());
            var stock = stock(period);
            out.put("stock", stock);
            out.put("advice", advice(stock));
            out.put("finishFirst", db.sql("""
                    select p.id, p.sku, p.title, p.status, p.stock_qty,
                           (select count(*) from enquiry e where e.product_id = p.id and not e.done) as enquiries,
                           coalesce(p.selling_price * p.stock_qty, 0) as value
                    from product p where p.status in ('DRAFT','IN_REVIEW')
                    order by enquiries desc, value desc, p.stock_qty desc limit 20""").query().listOfRows());
            return out;
        });
    }

    private Map<String, List<Map<String, Object>>> stock(int period) {
        var rows = db.sql("""
                        with sales as (
                          select l.product_id, sum(l.quantity) as units, count(distinct cast(o.created_at as date)) as selling_days
                          from shop_order o join order_line l on l.order_id = o.id
                          where o.status in ('CONFIRMED','FULFILLED') and o.created_at >= now() - make_interval(days => ?)
                          group by 1),
                        recent as (
                          select l.product_id, sum(l.quantity) as units from shop_order o join order_line l on l.order_id = o.id
                          where o.status in ('CONFIRMED','FULFILLED') and o.created_at >= now() - make_interval(days => ?) group by 1),
                        history as (
                          select least(?, greatest(0, cast(extract(day from now() - min(created_at)) as integer))) as days from shop_order)
                        select p.id, p.sku, p.title, p.stock_qty, coalesce(r.units, 0) as sold,
                               case when h.days >= ? and s.selling_days >= ? then floor(p.stock_qty * h.days / s.units) end as days_left,
                               p.published_at < now() - make_interval(days => ?) as old_enough
                        from product p cross join history h
                        left join sales s on s.product_id = p.id left join recent r on r.product_id = p.id
                        where p.status = 'PUBLISHED' order by p.sku""")
                .params(FORECAST_WINDOW_DAYS, period, FORECAST_WINDOW_DAYS, MIN_HISTORY_DAYS, MIN_SELLING_DAYS, period)
                .query().listOfRows();
        var out = new LinkedHashMap<String, List<Map<String, Object>>>();
        out.put("out", rows.stream().filter(r -> qty(r) == 0).toList());
        out.put("runningOut", rows.stream()
                .filter(r -> qty(r) > 0 && r.get("days_left") != null && ((Number) r.get("days_left")).intValue() <= 7).toList());
        out.put("notSelling", rows.stream()
                .filter(r -> qty(r) > 0 && ((Number) r.get("sold")).intValue() == 0 && Boolean.TRUE.equals(r.get("old_enough"))).toList());
        return out;
    }

    private static int qty(Map<String, Object> row) {
        return ((Number) row.get("stock_qty")).intValue();
    }

    private List<Map<String, String>> advice(Map<String, List<Map<String, Object>>> stock) {
        List<Map<String, String>> advice = new ArrayList<>();
        add(advice, stock.get("runningOut").size(), "Reorder soon", "will run out within a week at the recent rate of sale.", "/insights");
        add(advice, stock.get("out").size(), "Restock or unpublish", "shown to customers have no stock.", "/products");
        add(advice, stock.get("notSelling").size(), "Promote or reprice", "have had no recorded sale in this period.", "/share");
        add(advice, count("select count(*) from enquiry where not done and at < now() - interval '1 day'"),
                "Answer enquiries", "enquiries have waited more than a day.", "/orders");
        add(advice, count("select count(*) from shop_order where status = 'NEW'"), "Confirm orders", "orders are waiting.", "/orders");
        add(advice, count("select count(*) from product where status = 'PUBLISHED' and coalesce(description, '') = ''"),
                "Describe products", "published products have no description, so channel files leave them out.", "/channels");
        return advice;
    }

    private static void add(List<Map<String, String>> advice, long count, String title, String why, String link) {
        if (count > 0) {
            advice.add(Map.of("title", title, "why", count + " " + why, "link", link));
        }
    }

    private long count(String sql) {
        return db.sql(sql).query(BigDecimal.class).single().longValue();
    }
}
