package com.retailviya.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.retailviya.inventory.StockLedger;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

@RestController
@RequestMapping("/api/v1")
class ProductController {
    /** clientRef makes retries from an offline phone safe: the same capture is only stored once. */
    record Capture(@NotNull UUID clientRef,
                   @Pattern(regexp = "[!-~]{0,64}", message = "must be up to 64 printable characters without spaces") String barcode,
                   @Size(max = 200) String title,
                   @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal sellingPrice,
                   @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
                   @Min(0) @Max(1_000_000) Integer quantity,
                   @Size(max = 60) String locationCode) {
    }

    record Edit(@NotNull Integer version,
                @Pattern(regexp = "[!-~]{0,64}", message = "must be up to 64 printable characters without spaces") String barcode,
                @NotNull @Size(max = 200) String title, @NotNull @Size(max = 4000) String description,
                UUID categoryId,
                @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal sellingPrice,
                @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
                @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal costPrice,
                @Size(max = 60) String locationCode) {
    }

    record Movement(@NotNull UUID requestId, @NotNull Integer delta, @NotNull StockLedger.Kind kind,
                    @Size(max = 300) String reason) {
    }

    record Count(@NotNull UUID requestId, @NotNull @Min(0) @Max(1_000_000) Integer quantity) {
    }

    record NewCategory(@NotBlank @Size(max = 80) String name) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final ProductRepository products;
    private final StockLedger ledger;
    private final Audit audit;

    ProductController(JdbcClient db, TenantTx tx, ProductRepository products, StockLedger ledger, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.products = products;
        this.ledger = ledger;
        this.audit = audit;
    }

    @PostMapping("/products")
    ResponseEntity<Map<String, Object>> capture(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Capture c) {
        me.require(Permission.CAPTURE);
        return tx.run(me.tenantId(), () -> {
            // Locks the tenant row: serialises SKU numbering, the plan limit and duplicate submissions.
            var tenant = db.sql("select next_sku, product_limit from tenant where id = ? for update")
                    .param(me.tenantId()).query().singleRow();
            var existing = db.sql("select id from product where client_ref = ?").param(c.clientRef())
                    .query(UUID.class).optional();
            if (existing.isPresent()) {
                return ResponseEntity.ok(view(me, products.get(existing.get())));
            }
            String barcode = blankToNull(c.barcode());
            checkBarcode(barcode, null);
            long count = db.sql("select count(*) from product").query(Long.class).single();
            if (count >= ((Number) tenant.get("product_limit")).longValue()) {
                throw ApiException.forbidden("The product limit for this business has been reached.");
            }
            long number = ((Number) tenant.get("next_sku")).longValue();
            String sku = "SKU-%06d".formatted(number);
            db.sql("update tenant set next_sku = ? where id = ?").params(number + 1, me.tenantId()).update();
            checkPrices(c.sellingPrice(), c.mrp());
            UUID id = UUID.randomUUID();
            db.sql("""
                            insert into product(tenant_id, id, client_ref, sku, barcode, title, selling_price, mrp, location_code, created_by)
                            values (?,?,?,?,?,?,?,?,?,?)""")
                    .params(Arrays.asList(me.tenantId(), id, c.clientRef(), sku, barcode, trim(c.title()),
                            c.sellingPrice(), c.mrp(), blankToNull(c.locationCode()), me.id()))
                    .update();
            if (c.quantity() != null) {
                ledger.move(me, id, c.quantity(), StockLedger.Kind.OPENING, "Counted at capture", c.clientRef());
            }
            audit.record(me, "PRODUCT_CAPTURED", id, sku);
            return ResponseEntity.status(HttpStatus.CREATED).body(view(me, products.get(id)));
        });
    }

    @GetMapping("/products")
    Map<String, Object> list(@AuthenticationPrincipal CurrentUser me, @RequestParam(required = false) String status,
                             @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "50") int size) {
        return tx.run(me.tenantId(), () -> {
            var result = products.search(status, q, Math.max(page, 0), Math.clamp(size, 1, 200));
            @SuppressWarnings("unchecked")
            var items = (List<Map<String, Object>>) result.get("items");
            items.forEach(p -> view(me, p));
            return result;
        });
    }

    @GetMapping("/products/{id}")
    Map<String, Object> get(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id) {
        return tx.run(me.tenantId(), () -> {
            var p = view(me, products.get(id));
            p.put("images", db.sql("select id from product_image where product_id = ? order by created_at")
                    .param(id).query(UUID.class).list());
            p.put("history", db.sql("""
                    select a.action, a.detail, a.at, u.full_name from audit_event a
                    left join app_user u on u.id = a.user_id where a.entity_id = ? order by a.id desc limit 50""")
                    .param(id).query().listOfRows());
            p.put("movements", db.sql("""
                    select delta, balance, kind, reason, created_at from stock_movement
                    where product_id = ? order by created_at desc limit 50""").param(id).query().listOfRows());
            return p;
        });
    }

    /** Lets the capture screen warn before a second record is made for a barcode that already exists. */
    @GetMapping("/barcodes")
    Map<String, Object> lookup(@AuthenticationPrincipal CurrentUser me, @RequestParam String code) {
        return tx.run(me.tenantId(), () -> {
            var match = db.sql("select id from product where barcode = ? or sku = ?").params(code, code)
                    .query(UUID.class).optional().map(id -> view(me, products.get(id)));
            var out = new java.util.HashMap<String, Object>();
            out.put("checksumOk", Barcodes.checksumOk(code));
            out.put("product", match.orElse(null));
            return out;
        });
    }

    @PutMapping("/products/{id}")
    Map<String, Object> edit(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Edit e) {
        me.require(Permission.CAPTURE);
        return tx.run(me.tenantId(), () -> {
            var p = products.lock(id);
            String status = (String) p.get("status");
            boolean reviewer = me.can(Permission.REVIEW);
            if (!reviewer && !List.of("DRAFT", "CORRECTION_REQUIRED").contains(status)) {
                throw ApiException.forbidden("Only a reviewer can edit a submitted product.");
            }
            if (!e.version().equals(p.get("version"))) {
                throw ApiException.conflict("Someone else changed this product. Reload and try again.");
            }
            String barcode = blankToNull(e.barcode());
            checkBarcode(barcode, id);
            checkPrices(e.sellingPrice(), e.mrp());
            if (List.of("APPROVED", "PUBLISHED").contains(status) && (e.title().isBlank() || e.sellingPrice() == null)) {
                throw ApiException.badRequest("An approved product must keep a title and a selling price.");
            }
            if (e.categoryId() != null && db.sql("select count(*) from category where id = ?").param(e.categoryId())
                    .query(Long.class).single() == 0) {
                throw ApiException.badRequest("Unknown category.");
            }
            BigDecimal cost = me.can(Permission.VIEW_COST) ? e.costPrice() : (BigDecimal) p.get("cost_price");
            db.sql("""
                            update product set barcode=?, title=?, description=?, category_id=?, selling_price=?, mrp=?,
                              cost_price=?, location_code=?, version=version+1, updated_at=now() where id=?""")
                    .params(Arrays.asList(barcode, e.title().trim(), e.description().trim(), e.categoryId(),
                            e.sellingPrice(), e.mrp(), cost, blankToNull(e.locationCode()), id))
                    .update();
            audit.record(me, "PRODUCT_EDITED", id, "price " + p.get("selling_price") + " -> " + e.sellingPrice());
            return view(me, products.get(id));
        });
    }

    /** A physical count. Staff may count while a product is a draft; later changes need a stock permission. */
    @PostMapping("/products/{id}/count")
    Map<String, Object> count(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Count c) {
        me.require(Permission.CAPTURE);
        return tx.run(me.tenantId(), () -> {
            var p = products.lock(id);
            boolean draft = List.of("DRAFT", "CORRECTION_REQUIRED").contains(p.get("status"));
            if (!draft) {
                me.require(Permission.ADJUST_STOCK);
            }
            int current = (Integer) p.get("stock_qty");
            var kind = Boolean.TRUE.equals(p.get("stock_verified")) ? StockLedger.Kind.ADJUSTMENT : StockLedger.Kind.OPENING;
            ledger.move(me, id, c.quantity() - current, kind, "Physical count", c.requestId());
            audit.record(me, "STOCK_COUNTED", id, current + " -> " + c.quantity());
            return view(me, products.get(id));
        });
    }

    @PostMapping("/products/{id}/movements")
    Map<String, Object> move(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Movement m) {
        me.require(Permission.ADJUST_STOCK);
        boolean signOk = switch (m.kind()) {
            case RECEIPT, RETURN -> m.delta() > 0;
            case DAMAGE -> m.delta() < 0;
            case ADJUSTMENT -> m.delta() != 0;
            case OPENING, SALE -> false; // sales are written by order confirmation only
        };
        if (!signOk) {
            throw ApiException.badRequest("The quantity change does not match the movement type.");
        }
        return tx.run(me.tenantId(), () -> {
            ledger.move(me, id, m.delta(), m.kind(), blankToNull(m.reason()), m.requestId());
            audit.record(me, "STOCK_" + m.kind(), id, String.valueOf(m.delta()));
            return view(me, products.get(id));
        });
    }

    @GetMapping("/categories")
    List<Map<String, Object>> categories(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> db.sql("select id, name from category order by name").query().listOfRows());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> addCategory(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewCategory c) {
        me.require(Permission.REVIEW);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into category(tenant_id, id, name) values (?,?,?)").params(me.tenantId(), id, c.name().trim())
                    .update();
            audit.record(me, "CATEGORY_ADDED", id, c.name().trim());
            return Map.of("id", id);
        });
    }

    private void checkBarcode(String barcode, UUID ownId) {
        if (barcode == null) {
            return;
        }
        if (!Barcodes.checksumOk(barcode)) {
            throw ApiException.badRequest("The barcode check digit is wrong. Scan it again.");
        }
        var other = db.sql("select id, sku from product where barcode = ?").param(barcode).query().listOfRows();
        if (!other.isEmpty() && !other.getFirst().get("id").equals(ownId)) {
            throw ApiException.conflict("This barcode already belongs to " + other.getFirst().get("sku") + ".");
        }
    }

    private static void checkPrices(BigDecimal selling, BigDecimal mrp) {
        if (selling != null && mrp != null && selling.compareTo(mrp) > 0) {
            throw ApiException.badRequest("Selling price cannot be higher than MRP.");
        }
    }

    private static Map<String, Object> view(CurrentUser me, Map<String, Object> p) {
        if (!me.can(Permission.VIEW_COST)) {
            p.remove("cost_price");
        }
        return p;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
