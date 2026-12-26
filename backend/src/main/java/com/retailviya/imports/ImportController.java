package com.retailviya.imports;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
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
import org.springframework.web.multipart.MultipartFile;

import com.retailviya.catalog.Barcodes;
import com.retailviya.inventory.StockLedger;
import com.retailviya.media.ImageService;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

/**
 * Supplier imports, stores, bulk changes and stock reconciliation. An import only creates drafts: a supplier's
 * quantity is never treated as stock, and nothing is published.
 */
@RestController
@RequestMapping("/api/v1")
class ImportController {
    record NewSupplier(@NotBlank @Size(max = 120) String name) {
    }

    record SupplierEdit(@NotNull Boolean imagePermission, @Size(max = 500) String permissionNote) {
    }

    record ImportRow(String title, String barcode, String sellingPrice, String mrp, String costPrice, String supplierRef,
                     String category, String variantGroup, String variantLabel) {
    }

    record ImportRequest(UUID supplierId, @NotBlank @Size(max = 200) String fileName,
                         @Size(max = 4000) String mapping, boolean dryRun, Boolean allowSameName,
                         @NotEmpty @Size(max = Sheets.MAX_ROWS) List<@NotNull ImportRow> rows) {
    }

    record NewStore(@NotBlank @Size(max = 80) String name, @Size(max = 300) String address) {
    }

    record Bulk(@NotEmpty @Size(max = 200) List<UUID> ids, UUID storeId, UUID categoryId, @Size(max = 80) String variantGroup) {
    }

    record Variant(@Size(max = 80) String group, @Size(max = 80) String label, UUID storeId, @Size(max = 70) String brand) {
    }

    record CountLine(@NotBlank String sku, @NotNull Integer quantity) {
    }

    record Reconcile(@NotNull UUID requestId, boolean apply, @NotEmpty @Size(max = Sheets.MAX_ROWS) List<@Valid CountLine> lines) {
    }

    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageService images;
    private final StockLedger ledger;
    private final Audit audit;

    ImportController(JdbcClient db, TenantTx tx, ImageService images, StockLedger ledger, Audit audit) {
        this.db = db;
        this.tx = tx;
        this.images = images;
        this.ledger = ledger;
        this.audit = audit;
    }

    @GetMapping("/suppliers")
    List<Map<String, Object>> suppliers(@AuthenticationPrincipal CurrentUser me) {
        me.require(Permission.REVIEW);
        return tx.run(me.tenantId(), () -> db.sql("select id, name, mapping, image_permission, permission_note from supplier order by name")
                .query().listOfRows());
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> addSupplier(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewSupplier s) {
        me.require(Permission.REVIEW);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into supplier(tenant_id, id, name) values (?,?,?)").params(me.tenantId(), id, s.name().trim()).update();
            audit.record(me, "SUPPLIER_ADDED", id, s.name().trim());
            return Map.of("id", id);
        });
    }

    /** Recording that the business may publish a supplier's photographs is a publishing decision. */
    @PutMapping("/suppliers/{id}")
    void editSupplier(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody SupplierEdit s) {
        me.require(Permission.PUBLISH);
        if (s.imagePermission() && (s.permissionNote() == null || s.permissionNote().isBlank())) {
            throw ApiException.badRequest("Note who gave permission and when.");
        }
        tx.run(me.tenantId(), () -> {
            if (db.sql("update supplier set image_permission = ?, permission_note = ? where id = ?")
                    .params(Arrays.asList(s.imagePermission(), s.permissionNote(), id)).update() == 0) {
                throw ApiException.notFound("Supplier not found.");
            }
            audit.record(me, "SUPPLIER_PERMISSION", id, s.imagePermission() + ": " + s.permissionNote());
            return null;
        });
    }

    @PostMapping("/imports/preview")
    Map<String, Object> preview(@AuthenticationPrincipal CurrentUser me, @RequestParam("file") MultipartFile file) throws IOException {
        me.require(Permission.REVIEW);
        var rows = Sheets.read(String.valueOf(file.getOriginalFilename()), file.getBytes());
        return Map.of("headings", rows.getFirst(), "rows", rows.subList(1, rows.size()));
    }

    @PostMapping("/imports")
    Map<String, Object> run(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody ImportRequest r) {
        me.require(Permission.REVIEW);
        return tx.run(me.tenantId(), () -> {
            var tenant = db.sql("select next_sku, product_limit from tenant where id = ? for update")
                    .param(me.tenantId()).query().singleRow();
            if (r.supplierId() != null && count("select count(*) from supplier where id = ?", r.supplierId()) == 0) {
                throw ApiException.badRequest("Unknown supplier.");
            }
            long sku = ((Number) tenant.get("next_sku")).longValue();
            long total = count("select count(*) from product");
            long limit = ((Number) tenant.get("product_limit")).longValue();
            Set<String> barcodes = new HashSet<>();
            Set<String> refs = new HashSet<>();
            Set<String> titles = new HashSet<>();
            List<Map<String, Object>> problems = new ArrayList<>();
            int created = 0;
            for (int i = 0; i < r.rows().size(); i++) {
                ImportRow row = r.rows().get(i);
                String title = cut(row.title(), 200);
                String barcode = blank(row.barcode());
                String ref = blank(row.supplierRef()) == null ? null : cut(row.supplierRef(), 80);
                String problem = null;
                BigDecimal selling = null;
                BigDecimal mrp = null;
                BigDecimal cost = null;
                try {
                    selling = money(row.sellingPrice());
                    mrp = money(row.mrp());
                    cost = money(row.costPrice());
                } catch (NumberFormatException e) {
                    problem = "A price is not a valid amount.";
                }
                if (problem == null) {
                    if (title.isEmpty()) {
                        problem = "No name.";
                    } else if (selling != null && mrp != null && selling.compareTo(mrp) > 0) {
                        problem = "Selling price is above MRP.";
                    } else if (barcode != null && (!barcode.matches("[!-~]{1,64}") || !Barcodes.checksumOk(barcode))) {
                        problem = "The barcode is not valid.";
                    } else if (barcode != null && (!barcodes.add(barcode) || count("select count(*) from product where barcode = ?", barcode) > 0)) {
                        problem = "Duplicate barcode.";
                    } else if (ref != null && r.supplierId() != null && (!refs.add(ref)
                            || count("select count(*) from product where supplier_id = ? and supplier_ref = ?", r.supplierId(), ref) > 0)) {
                        problem = "This supplier code is already imported.";
                    } else if (!Boolean.TRUE.equals(r.allowSameName()) && (!titles.add(title.toLowerCase())
                            || count("select count(*) from product where lower(title) = lower(?)", title) > 0)) {
                        problem = "A product with this name already exists.";
                    } else if (total + created >= limit) {
                        problem = "The product limit has been reached.";
                    }
                }
                if (problem != null) {
                    problems.add(Map.of("row", i + 1, "title", title, "problem", problem));
                    continue;
                }
                created++;
                if (r.dryRun()) {
                    continue;
                }
                UUID id = UUID.randomUUID();
                db.sql("""
                                insert into product(tenant_id, id, client_ref, sku, barcode, title, selling_price, mrp, cost_price,
                                  category_id, supplier_id, supplier_ref, variant_group, variant_label, created_by)
                                values (?,?,?,?,?,?,?,?,?,(select id from category where lower(name) = lower(?)),cast(? as uuid),?,?,?,?)""")
                        .params(Arrays.asList(me.tenantId(), id, UUID.randomUUID(), "SKU-%06d".formatted(sku++), barcode, title,
                                selling, mrp, me.can(Permission.VIEW_COST) ? cost : null, blank(row.category()),
                                r.supplierId() == null ? null : r.supplierId().toString(), r.supplierId() == null ? null : ref,
                                blank(cut(row.variantGroup(), 80)), blank(cut(row.variantLabel(), 80)), me.id()))
                        .update();
                audit.record(me, "PRODUCT_IMPORTED", id, cut(r.fileName(), 200));
            }
            if (!r.dryRun()) {
                db.sql("update tenant set next_sku = ? where id = ?").params(sku, me.tenantId()).update();
                db.sql("insert into import_batch(tenant_id, id, supplier_id, file_name, created, skipped, created_by) values (?,?,cast(? as uuid),?,?,?,?)")
                        .params(Arrays.asList(me.tenantId(), UUID.randomUUID(), r.supplierId() == null ? null : r.supplierId().toString(),
                                r.fileName(), created, problems.size(), me.id()))
                        .update();
                if (r.supplierId() != null && r.mapping() != null) {
                    db.sql("update supplier set mapping = ? where id = ?").params(r.mapping(), r.supplierId()).update();
                }
            }
            return Map.of("created", created, "problems", problems, "dryRun", r.dryRun());
        });
    }

    /** A ZIP (or several pictures) named after the SKU, barcode or supplier code: SKU-000001.jpg, SKU-000001_2.jpg. */
    @PostMapping("/imports/images")
    Map<String, Object> pictures(@AuthenticationPrincipal CurrentUser me, @RequestParam("file") List<MultipartFile> files,
                                 @RequestParam(required = false) UUID supplierId) throws IOException {
        me.require(Permission.REVIEW);
        Map<String, byte[]> found = new LinkedHashMap<>();
        long size = 0;
        for (MultipartFile file : files) {
            String name = String.valueOf(file.getOriginalFilename());
            if (!name.toLowerCase().endsWith(".zip")) {
                found.put(name, file.getBytes());
                continue;
            }
            // Entry names are only used for matching, never as paths.
            try (var zip = new ZipInputStream(new ByteArrayInputStream(file.getBytes()))) {
                for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    if (entry.isDirectory() || !entry.getName().toLowerCase().matches(".*\\.(jpe?g|png)")) {
                        continue;
                    }
                    byte[] bytes = zip.readNBytes(15_000_001);
                    size += bytes.length;
                    if (bytes.length > 15_000_000 || size > 100_000_000 || found.size() >= 200) {
                        throw ApiException.badRequest("The ZIP is too big: 200 pictures, 15 MB each, 100 MB in all.");
                    }
                    found.put(entry.getName(), bytes);
                }
            }
        }
        List<Map<String, String>> results = new ArrayList<>();
        for (var picture : found.entrySet()) {
            String base = picture.getKey().replaceAll("^.*[/\\\\]", "").replaceAll("\\.[^.]*$", "");
            String code = base.replaceAll("_\\d{1,2}$", "");
            String outcome;
            try {
                outcome = tx.run(me.tenantId(), () -> {
                    if (supplierId != null && count("select count(*) from supplier where id = ?", supplierId) == 0) {
                        throw ApiException.badRequest("Unknown supplier.");
                    }
                    var match = db.sql("select id from product where sku in (?,?) or barcode in (?,?) or supplier_ref in (?,?)")
                            .params(base, code, base, code, base, code).query(UUID.class).list();
                    if (match.size() != 1) {
                        throw ApiException.badRequest(match.isEmpty() ? "No product matches." : "More than one product matches.");
                    }
                    images.add(me, match.getFirst(), picture.getValue(), supplierId);
                    return "Added";
                });
            } catch (ApiException e) {
                outcome = e.getMessage();
            }
            results.add(Map.of("file", picture.getKey(), "result", outcome));
        }
        return Map.of("results", results);
    }

    @GetMapping("/stores")
    List<Map<String, Object>> stores(@AuthenticationPrincipal CurrentUser me) {
        return tx.run(me.tenantId(), () -> db.sql("select id, name, address from store order by name").query().listOfRows());
    }

    @PostMapping("/stores")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> addStore(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody NewStore s) {
        me.require(Permission.MANAGE_BUSINESS);
        UUID id = UUID.randomUUID();
        return tx.run(me.tenantId(), () -> {
            db.sql("insert into store(tenant_id, id, name, address) values (?,?,?,?)")
                    .params(me.tenantId(), id, s.name().trim(), s.address() == null ? "" : s.address().trim()).update();
            audit.record(me, "STORE_ADDED", id, s.name().trim());
            return Map.of("id", id);
        });
    }

    /** Sets store, category or variant group on many products. Empty values are left as they are. */
    @PostMapping("/products/bulk")
    Map<String, Object> bulk(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Bulk b) {
        me.require(Permission.REVIEW);
        return tx.run(me.tenantId(), () -> {
            int changed = 0;
            for (UUID id : b.ids()) {
                changed += db.sql("""
                                update product set store_id = coalesce(cast(? as uuid), store_id),
                                  category_id = coalesce(cast(? as uuid), category_id),
                                  variant_group = coalesce(?, variant_group), version = version + 1, updated_at = now()
                                where id = ?""")
                        .params(Arrays.asList(string(b.storeId()), string(b.categoryId()), blank(b.variantGroup()), id)).update();
                audit.record(me, "BULK_EDITED", id, null);
            }
            return Map.of("changed", changed);
        });
    }

    @PutMapping("/products/{id}/placement")
    void placement(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID id, @Valid @RequestBody Variant v) {
        me.require(Permission.REVIEW);
        tx.run(me.tenantId(), () -> {
            if (db.sql("update product set variant_group = ?, variant_label = ?, store_id = cast(? as uuid), brand = ?, version = version + 1, updated_at = now() where id = ?")
                    .params(Arrays.asList(blank(v.group()), blank(v.label()), string(v.storeId()), blank(v.brand()), id)).update() == 0) {
                throw ApiException.notFound("Product not found.");
            }
            audit.record(me, "PLACEMENT_EDITED", id, null);
            return null;
        });
    }

    /** Compares a counted list with recorded stock. Applying it writes ledger movements, once per request id. */
    @PostMapping("/inventory/reconcile")
    Map<String, Object> reconcile(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody Reconcile r) {
        me.require(Permission.ADJUST_STOCK);
        return tx.run(me.tenantId(), () -> {
            List<Map<String, Object>> lines = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (CountLine line : r.lines()) {
                if (line.quantity() < 0 || line.quantity() > 1_000_000 || !seen.add(line.sku().trim())) {
                    lines.add(Map.of("sku", line.sku(), "problem", "Invalid quantity or repeated SKU."));
                    continue;
                }
                var p = db.sql("select id, title, stock_qty, stock_verified from product where sku = ? or barcode = ? for update")
                        .params(line.sku().trim(), line.sku().trim()).query().listOfRows();
                if (p.size() != 1) {
                    lines.add(Map.of("sku", line.sku(), "problem", "No single product matches."));
                    continue;
                }
                UUID id = (UUID) p.getFirst().get("id");
                int recorded = (Integer) p.getFirst().get("stock_qty");
                boolean verified = (Boolean) p.getFirst().get("stock_verified");
                lines.add(Map.of("sku", line.sku(), "title", p.getFirst().get("title"), "recorded", recorded,
                        "counted", line.quantity()));
                if (r.apply() && (!verified || recorded != line.quantity())) {
                    UUID request = UUID.nameUUIDFromBytes((r.requestId() + ":" + id).getBytes());
                    ledger.move(me, id, line.quantity() - recorded,
                            verified ? StockLedger.Kind.ADJUSTMENT : StockLedger.Kind.OPENING, "Reconciliation", request);
                    audit.record(me, "STOCK_RECONCILED", id, recorded + " -> " + line.quantity());
                }
            }
            return Map.of("lines", lines, "applied", r.apply());
        });
    }

    private long count(String sql, Object... params) {
        return db.sql(sql).params(params).query(Long.class).single();
    }

    private static BigDecimal money(String text) {
        if (blank(text) == null) {
            return null;
        }
        BigDecimal value = new BigDecimal(text.replaceAll("(?i)rs\\.?|inr|₹|,|\\s|/-", ""));
        if (value.signum() <= 0 || value.scale() > 2 || value.precision() - value.scale() > 10) {
            throw new NumberFormatException();
        }
        return value;
    }

    private static String string(UUID id) {
        return id == null ? null : id.toString();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.replace("\u0000", "").strip();
    }

    private static String cut(String s, int max) {
        String t = blank(s);
        return t == null ? "" : t.substring(0, Math.min(t.length(), max));
    }
}
