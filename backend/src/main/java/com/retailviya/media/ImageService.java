package com.retailviya.media;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.retailviya.ai.AiQueue;
import com.retailviya.platform.ApiException;
import com.retailviya.platform.Audit;
import com.retailviya.platform.CurrentUser;

/** The one way a photograph is added to a product. Must run inside a TenantTx, after the caller's access check. */
@Component
public class ImageService {
    private static final int MAX_PER_PRODUCT = 12;

    private final JdbcClient db;
    private final ImageStore store;
    private final Audit audit;
    private final AiQueue ai;

    ImageService(JdbcClient db, ImageStore store, Audit audit, AiQueue ai) {
        this.db = db;
        this.store = store;
        this.audit = audit;
        this.ai = ai;
    }

    public UUID add(CurrentUser me, UUID productId, byte[] bytes, UUID supplierId) {
        String hash = sha256(bytes);
        var existing = db.sql("select id from product_image where product_id = ? and sha256 = ?")
                .params(productId, hash).query(UUID.class).optional();
        if (existing.isPresent()) {
            return existing.get();
        }
        if (db.sql("select count(*) from product_image where product_id = ?").param(productId)
                .query(Long.class).single() >= MAX_PER_PRODUCT) {
            throw ApiException.badRequest("A product can have at most " + MAX_PER_PRODUCT + " photographs.");
        }
        UUID id = UUID.randomUUID();
        var stored = store.save(me.tenantId(), id, bytes);
        db.sql("""
                        insert into product_image(tenant_id, id, product_id, content_type, width, height, byte_size, sha256, supplier_id)
                        values (?,?,?,?,?,?,?,?,cast(? as uuid))""")
                .params(Arrays.asList(me.tenantId(), id, productId, stored.contentType(), stored.width(), stored.height(),
                        (long) bytes.length, hash, supplierId == null ? null : supplierId.toString()))
                .update();
        ai.photoAdded(me.tenantId(), productId, id);
        audit.record(me, "PHOTO_ADDED", productId, stored.width() + "x" + stored.height());
        return id;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
