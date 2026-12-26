package com.retailviya.media;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.retailviya.ai.AiQueue;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

@RestController
@RequestMapping("/api/v1")
class ImageController {
    private static final int MAX_PER_PRODUCT = 12;

    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageStore store;
    private final Audit audit;
    private final AiQueue ai;

    ImageController(JdbcClient db, TenantTx tx, ImageStore store, Audit audit, AiQueue ai) {
        this.ai = ai;
        this.db = db;
        this.tx = tx;
        this.store = store;
        this.audit = audit;
    }

    @PostMapping("/products/{productId}/images")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> upload(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID productId,
                               @RequestParam("file") MultipartFile file) throws IOException {
        me.require(Permission.CAPTURE);
        byte[] bytes = file.getBytes();
        String hash = sha256(bytes);
        return tx.run(me.tenantId(), () -> {
            requireEditable(me, productId);
            var existing = db.sql("select id from product_image where product_id = ? and sha256 = ?")
                    .params(productId, hash).query(UUID.class).optional();
            if (existing.isPresent()) {
                return Map.of("id", existing.get());
            }
            if (db.sql("select count(*) from product_image where product_id = ?").param(productId)
                    .query(Long.class).single() >= MAX_PER_PRODUCT) {
                throw ApiException.badRequest("A product can have at most " + MAX_PER_PRODUCT + " photographs.");
            }
            UUID id = UUID.randomUUID();
            var stored = store.save(me.tenantId(), id, bytes);
            db.sql("""
                            insert into product_image(tenant_id, id, product_id, content_type, width, height, byte_size, sha256)
                            values (?,?,?,?,?,?,?,?)""")
                    .params(me.tenantId(), id, productId, stored.contentType(), stored.width(), stored.height(),
                            (long) bytes.length, hash)
                    .update();
            ai.photoAdded(me.tenantId(), productId, id);
            audit.record(me, "PHOTO_ADDED", productId, stored.width() + "x" + stored.height());
            return Map.of("id", id);
        });
    }

    @DeleteMapping("/products/{productId}/images/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID productId, @PathVariable UUID imageId) {
        me.require(Permission.CAPTURE);
        tx.run(me.tenantId(), () -> {
            String status = requireEditable(me, productId);
            long count = db.sql("select count(*) from product_image where product_id = ?").param(productId)
                    .query(Long.class).single();
            if (count <= 1 && List.of("APPROVED", "PUBLISHED").contains(status)) {
                throw ApiException.badRequest("An approved product must keep at least one photograph.");
            }
            if (db.sql("delete from product_image where id = ? and product_id = ?").params(imageId, productId).update() == 0) {
                throw ApiException.notFound("Photograph not found.");
            }
            audit.record(me, "PHOTO_REMOVED", productId, imageId.toString());
            return null;
        });
        // Files go only after the database change has committed.
        store.delete(me.tenantId(), imageId);
    }

    @GetMapping("/images/{imageId}/{variant}")
    ResponseEntity<Resource> view(@AuthenticationPrincipal CurrentUser me, @PathVariable UUID imageId,
                                  @PathVariable ImageStore.Variant variant) {
        String type = tx.run(me.tenantId(), () -> db.sql("select content_type from product_image where id = ?")
                .param(imageId).query(String.class).optional()
                .orElseThrow(() -> ApiException.notFound("Photograph not found.")));
        if (!java.nio.file.Files.exists(store.path(me.tenantId(), imageId, variant))) {
            throw ApiException.notFound("Photograph not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .contentType(variant == ImageStore.Variant.original ? MediaType.parseMediaType(type)
                        : variant == ImageStore.Variant.transparent ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .body(new FileSystemResource(store.path(me.tenantId(), imageId, variant)));
    }

    private String requireEditable(CurrentUser me, UUID productId) {
        String status = db.sql("select status from product where id = ? for update").param(productId)
                .query(String.class).optional().orElseThrow(() -> ApiException.notFound("Product not found."));
        if (!me.can(Permission.REVIEW) && !List.of("DRAFT", "CORRECTION_REQUIRED").contains(status)) {
            throw ApiException.forbidden("Only a reviewer can change a submitted product.");
        }
        return status;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
