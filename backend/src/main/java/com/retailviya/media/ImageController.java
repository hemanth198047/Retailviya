package com.retailviya.media;

import java.io.IOException;
import java.time.Duration;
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

import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.Permission;
import com.retailviya.platform.TenantTx;

@RestController
@RequestMapping("/api/v1")
class ImageController {
    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageStore store;
    private final Audit audit;
    private final ImageService images;

    ImageController(JdbcClient db, TenantTx tx, ImageStore store, Audit audit, ImageService images) {
        this.images = images;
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
        return tx.run(me.tenantId(), () -> {
            requireEditable(me, productId);
            return Map.of("id", images.add(me, productId, bytes, null));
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
}
