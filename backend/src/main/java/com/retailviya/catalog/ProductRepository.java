package com.retailviya.catalog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.retailviya.platform.ApiException;

/** Every method must run inside a TenantTx; row-level security scopes the rows. */
@Repository
public class ProductRepository {
    private static final String SELECT = """
            select p.id, p.sku, p.barcode, p.title, p.description, p.category_id, c.name as category,
                   p.mrp, p.selling_price, p.cost_price, p.location_code, p.store_id, p.variant_group, p.variant_label, p.supplier_id, p.brand, p.status, p.status_reason,
                   p.stock_verified, p.stock_qty, p.version, p.created_by, p.updated_at,
                   (select i.id from product_image i where i.product_id = p.id order by i.created_at limit 1) as image_id,
                   (select count(*) from product_image i where i.product_id = p.id) as image_count,
                   (select i.id from product_image i left join supplier s on s.id = i.supplier_id
                     where i.product_id = p.id and (s.id is null or s.image_permission) order by i.created_at limit 1) as marketing_image_id
            from product p left join category c on c.id = p.category_id""";

    private final JdbcClient db;

    ProductRepository(JdbcClient db) {
        this.db = db;
    }

    public Map<String, Object> get(UUID id) {
        return db.sql(SELECT + " where p.id = ?").param(id).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Product not found."));
    }

    public Map<String, Object> lock(UUID id) {
        db.sql("select id from product where id = ? for update").param(id).query(UUID.class).optional()
                .orElseThrow(() -> ApiException.notFound("Product not found."));
        return get(id);
    }

    public Map<String, Object> search(String status, String q, int page, int size) {
        StringBuilder where = new StringBuilder(" where 1=1");
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            where.append(" and p.status = ?");
            params.add(status);
        }
        if (q != null && !q.isBlank()) {
            where.append(" and (p.title ilike ? or p.sku ilike ? or p.barcode = ?)");
            String like = "%" + q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            params.add(like);
            params.add(like);
            params.add(q.trim());
        }
        long total = db.sql("select count(*) from product p" + where).params(params).query(Long.class).single();
        params.add(size);
        params.add((long) page * size);
        var items = db.sql(SELECT + where + " order by p.updated_at desc, p.id limit ? offset ?").params(params)
                .query().listOfRows();
        var out = new LinkedHashMap<String, Object>();
        out.put("total", total);
        out.put("page", page);
        out.put("items", items);
        return out;
    }
}
