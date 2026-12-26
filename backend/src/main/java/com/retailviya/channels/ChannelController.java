package com.retailviya.channels;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Csv;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/** Product files for other sales channels, and orders brought back from them. Nothing is sent automatically. */
@RestController
@RequestMapping("/api/v1/channels")
class ChannelController {
    record Line(@NotBlank @Size(max = 60) String orderRef, @NotBlank @Size(max = 60) String sku,
                @NotNull @Min(1) @Max(10_000) Integer quantity,
                @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal price) {
    }

    record OrderImport(@NotBlank @Size(max = 40) String channel, @NotEmpty @Size(max = 500) List<@Valid @NotNull Line> lines) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final Audit audit;

    ChannelController(JdbcClient db, TenantTx tx, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.audit = audit;
    }

    /** What is available here and what is waiting on somebody outside this system. */
    @GetMapping
    Map<String, Object> list(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.PUBLISH);
        return tx.run(me.tenantId(), () -> {
            List<Map<String, Object>> feeds = new ArrayList<>();
            for (ChannelAdapter channel : ChannelAdapter.values()) {
                var checked = check(me, channel);
                var out = new LinkedHashMap<String, Object>();
                out.put("key", channel.name());
                out.put("label", channel.label);
                out.put("ready", checked.ready().size());
                out.put("problemCount", checked.problems().size());
                out.put("problems", checked.problems().stream().limit(100).toList());
                feeds.add(out);
            }
            var catalogueOn = db.sql("select catalogue_on from tenant where id = ?").param(me.tenantId())
                    .query(Boolean.class).single();
            return Map.of("catalogueOn", catalogueOn, "feeds", feeds,
                    "history", db.sql("select channel, action, included, problems, at from channel_event order by id desc limit 20")
                            .query().listOfRows(),
                    "blocked", List.of(
                            Map.of("name", "Automatic posting to Facebook and Instagram", "needs", "A Meta business account, a developer app and Meta's app review"),
                            Map.of("name", "WhatsApp Business API", "needs", "Meta business verification and a paid messaging account"),
                            Map.of("name", "Google Business and Merchant connections", "needs", "Google accounts and approved API access"),
                            Map.of("name", "Marketplace listing and order sync (Amazon, Flipkart)", "needs", "Seller accounts and each marketplace's API approval"),
                            Map.of("name", "Abhixo", "needs", "Access to the Abhixo code and a decision on which system owns stock")));
        });
    }

    @GetMapping("/{channel}/feed.csv")
    ResponseEntity<String> feed(@AuthenticationPrincipal CurrentUser me, @PathVariable ChannelAdapter channel) {
        me.require(Permission.PUBLISH);
        String base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        return tx.run(me.tenantId(), () -> {
            var shop = db.sql("select slug, currency, catalogue_on from tenant where id = ?").param(me.tenantId()).query().singleRow();
            if (!(Boolean) shop.get("catalogue_on")) {
                throw ApiException.badRequest("Switch on the public catalogue first: the file links to it.");
            }
            var checked = check(me, channel);
            StringBuilder csv = new StringBuilder(Csv.line(ChannelAdapter.COLUMNS));
            for (var p : checked.ready()) {
                String catalogue = base + "/c/" + shop.get("slug");
                csv.append(Csv.line(channel.row(p, shop.get("currency").toString().trim(), catalogue + "/p/" + p.get("sku"),
                        base + "/api/public/catalogue/" + shop.get("slug") + "/images/" + p.get("image_id") + "/display")));
            }
            log(me, channel.name(), "FEED", checked.ready().size(), checked.problems().size());
            audit.record(me, "FEED_DOWNLOADED", me.tenantId(), channel.name());
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + channel.name().toLowerCase() + "-products.csv\"")
                    .body(csv.toString());
        });
    }

    /** Orders are recorded as new; confirming one deducts stock through the normal order screen. */
    @PostMapping("/orders")
    Map<String, Object> importOrders(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody OrderImport body) {
        me.require(Permission.MANAGE_TASKS);
        String channel = body.channel().strip();
        if (channel.equalsIgnoreCase("SHOP")) {
            throw ApiException.badRequest("Name the marketplace the orders came from.");
        }
        return tx.run(me.tenantId(), () -> {
            long number = db.sql("select next_order from tenant where id = ? for update").param(me.tenantId()).query(Long.class).single();
            Map<String, List<Line>> orders = new LinkedHashMap<>();
            body.lines().forEach(l -> orders.computeIfAbsent(l.orderRef().strip(), k -> new ArrayList<>()).add(l));
            int imported = 0;
            List<Map<String, String>> problems = new ArrayList<>();
            for (var order : orders.entrySet()) {
                if (db.sql("select count(*) from shop_order where channel = ? and external_ref = ?").params(channel, order.getKey())
                        .query(Long.class).single() > 0) {
                    problems.add(Map.of("order", order.getKey(), "problem", "Already imported."));
                    continue;
                }
                Map<UUID, Object[]> lines = new LinkedHashMap<>();
                String unknown = null;
                BigDecimal total = BigDecimal.ZERO;
                for (Line l : order.getValue()) {
                    var p = db.sql("select id, title from product where sku = ? or barcode = ?").params(l.sku().strip(), l.sku().strip())
                            .query().listOfRows();
                    if (p.size() != 1 || lines.containsKey((UUID) p.getFirst().get("id"))) {
                        unknown = l.sku();
                        break;
                    }
                    total = total.add(l.price().multiply(BigDecimal.valueOf(l.quantity())));
                    lines.put((UUID) p.getFirst().get("id"), new Object[]{p.getFirst().get("title"), l.price(), l.quantity()});
                }
                if (unknown != null) {
                    problems.add(Map.of("order", order.getKey(), "problem", "Unknown or repeated product " + unknown + "."));
                    continue;
                }
                UUID id = UUID.randomUUID();
                db.sql("""
                                insert into shop_order(tenant_id, id, request_id, number, fulfilment, total, channel, external_ref)
                                values (?,?,?,?,'DELIVERY',?,?,?)""")
                        .params(me.tenantId(), id, UUID.randomUUID(), number++, total, channel, order.getKey()).update();
                lines.forEach((product, l) -> db.sql(
                                "insert into order_line(tenant_id, order_id, product_id, title, price, quantity) values (?,?,?,?,?,?)")
                        .params(me.tenantId(), id, product, l[0], l[1], l[2]).update());
                imported++;
            }
            db.sql("update tenant set next_order = ? where id = ?").params(number, me.tenantId()).update();
            log(me, channel, "ORDERS", imported, problems.size());
            audit.record(me, "ORDERS_IMPORTED", me.tenantId(), channel + ": " + imported);
            return Map.of("imported", imported, "problems", problems);
        });
    }

    private record Checked(List<Map<String, Object>> ready, List<Map<String, Object>> problems) {
    }

    private Checked check(CurrentUser me, ChannelAdapter channel) {
        List<Map<String, Object>> ready = new ArrayList<>();
        List<Map<String, Object>> problems = new ArrayList<>();
        db.sql("""
                select p.id, p.sku, p.barcode, p.title, p.description, p.brand, p.variant_group, p.selling_price, p.stock_qty,
                  (select i.id from product_image i left join supplier s on s.id = i.supplier_id
                    where i.product_id = p.id and (s.id is null or s.image_permission) order by i.created_at limit 1) as image_id
                from product p where p.status = 'PUBLISHED' order by p.sku""").query().listOfRows().forEach(p -> {
            var found = channel.problems(p);
            if (found.isEmpty()) {
                ready.add(p);
            } else {
                problems.add(Map.of("id", p.get("id"), "sku", p.get("sku"), "problem", String.join(", ", found)));
            }
        });
        return new Checked(ready, problems);
    }

    private void log(CurrentUser me, String channel, String action, int included, int problems) {
        db.sql("insert into channel_event(tenant_id, channel, action, included, problems) values (?,?,?,?,?)")
                .params(me.tenantId(), channel, action, included, problems).update();
    }
}
