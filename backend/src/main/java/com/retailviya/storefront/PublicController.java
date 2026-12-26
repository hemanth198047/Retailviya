package com.retailviya.storefront;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.media.ImageStore;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.AppProperties;
import com.retailviya.platform.TenantTx;

/**
 * The anonymous digital catalogue. It exposes published products only, with no cost price, exact stock
 * quantity or original photograph.
 */
@RestController
@RequestMapping("/api/public")
class PublicController {
    private record Shop(UUID id, String name, String currency, String whatsapp) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageStore store;
    private final AppProperties props;

    PublicController(JdbcClient db, TenantTx tx, ImageStore store, AppProperties props) {
        this.db = db;
        this.tx = tx;
        this.store = store;
        this.props = props;
    }

    @GetMapping("/meta")
    Map<String, Object> meta() {
        return Map.of("productName", props.productName(), "allowRegistration", props.allowRegistration(),
                "supportContact", java.util.Objects.toString(props.supportContact(), ""),
                "languages", props.publicLanguages());
    }

    /** The whole catalogue, one saved collection of it, or one product by SKU. */
    @GetMapping("/catalogue/{slug}")
    Map<String, Object> catalogue(@PathVariable String slug, @RequestParam(defaultValue = "") String q,
                                  @RequestParam(defaultValue = "0") int page, @RequestParam(required = false) UUID collection,
                                  @RequestParam(defaultValue = "") String sku) {
        Shop shop = shop(slug);
        String like = "%" + q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return tx.run(shop.id(), () -> {
            var out = new LinkedHashMap<String, Object>();
            var where = new StringBuilder(" from product p left join category c on c.id = p.category_id where p.status = 'PUBLISHED' and p.title ilike ?");
            var params = new java.util.ArrayList<Object>(List.of(like));
            if (collection != null) {
                var found = db.sql("select name, template from collection where id = ?").param(collection).query().listOfRows()
                        .stream().findFirst().orElseThrow(() -> ApiException.notFound("Catalogue not found."));
                out.put("collection", found);
                where.append(" and p.id = any((select product_ids from collection where id = ?)::uuid[])");
                params.add(collection);
            }
            if (!sku.isBlank()) {
                where.append(" and (p.sku = ? or p.variant_group = (select v.variant_group from product v where v.sku = ? and v.status = 'PUBLISHED'))");
                params.add(sku);
                params.add(sku);
            }
            long total = db.sql("select count(*)" + where).params(params).query(Long.class).single();
            params.add(Math.max(page, 0) * 48L);
            List<Map<String, Object>> items = db.sql("""
                            select p.id, p.sku, p.title, p.description, p.selling_price, p.mrp, c.name as category,
                                   p.variant_group, p.variant_label, p.stock_qty > 0 as available,
                                   (select i.id from product_image i left join supplier s on s.id = i.supplier_id
                                     where i.product_id = p.id and (s.id is null or s.image_permission) order by i.created_at limit 1) as image_id
                            """ + where + " order by p.published_at desc, p.id limit 48 offset ?")
                    .params(params).query().listOfRows();
            out.put("name", shop.name());
            out.put("currency", shop.currency());
            out.put("whatsapp", shop.whatsapp());
            out.put("total", total);
            db.sql("select delivery_on, delivery_fee from tenant where id = ? and store_on").param(shop.id()).query()
                    .listOfRows().stream().findFirst().ifPresent(store -> out.put("store", store));
            out.put("items", items);
            return out;
        });
    }

    @GetMapping("/catalogue/{slug}/images/{imageId}/{variant}")
    ResponseEntity<Resource> image(@PathVariable String slug, @PathVariable UUID imageId,
                                   @PathVariable ImageStore.Variant variant) {
        Shop shop = shop(slug);
        if (variant != ImageStore.Variant.display && variant != ImageStore.Variant.thumb) {
            throw ApiException.notFound("Not found.");
        }
        Boolean useCutout = tx.run(shop.id(), () -> db.sql("""
                        select i.use_cutout from product_image i join product p on p.id = i.product_id
                        left join supplier s on s.id = i.supplier_id
                        where i.id = ? and p.status = 'PUBLISHED' and (s.id is null or s.image_permission)""").param(imageId).query(Boolean.class).optional().orElse(null));
        if (useCutout == null) {
            throw ApiException.notFound("Not found.");
        }
        if (useCutout) {
            variant = variant == ImageStore.Variant.thumb ? ImageStore.Variant.cutoutthumb : ImageStore.Variant.cutout;
        }
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .contentType(MediaType.IMAGE_JPEG)
                .body(new FileSystemResource(store.path(shop.id(), imageId, variant)));
    }

    private Shop shop(String slug) {
        return db.sql("select id, name, currency, whatsapp from tenant where slug = ? and catalogue_on and not suspended")
                .param(slug)
                .query((rs, n) -> new Shop(rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getString("currency"), rs.getString("whatsapp")))
                .optional().orElseThrow(() -> ApiException.notFound("This catalogue is not available."));
    }
}
