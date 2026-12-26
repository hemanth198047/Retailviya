package com.retailviya.media;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.CurrentUser;
import com.retailviya.platform.TenantTx;

@RestController
class VisualSearchController {
    private static final int CLOSE_ENOUGH = 14;

    private final JdbcClient db;
    private final TenantTx tx;
    private final ImageStore store;

    VisualSearchController(JdbcClient db, TenantTx tx, ImageStore store) {
        this.db = db;
        this.tx = tx;
        this.store = store;
    }

    /** Finds products with a photograph that looks much like this one. */
    @PostMapping("/api/v1/images/search")
    List<Map<String, Object>> search(@AuthenticationPrincipal CurrentUser me, @RequestParam("file") MultipartFile file)
            throws IOException {
        var temp = java.nio.file.Files.createTempFile("search", ".img");
        Long wanted;
        try {
            file.transferTo(temp);
            try (var in = ImageIO.createImageInputStream(temp.toFile())) {
                var readers = ImageIO.getImageReaders(in);
                if (!readers.hasNext()) {
                    throw ApiException.badRequest("Choose a JPEG or PNG photograph.");
                }
                var reader = readers.next();
                reader.setInput(in);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 40_000_000L) {
                    throw ApiException.badRequest("That photograph is too large.");
                }
                reader.dispose();
            }
            wanted = ImageHash.of(temp);
        } finally {
            java.nio.file.Files.deleteIfExists(temp);
        }
        if (wanted == null) {
            throw ApiException.badRequest("Choose a JPEG or PNG photograph.");
        }
        return tx.run(me.tenantId(), () -> {
            // Photographs are hashed the first time somebody searches.
            for (UUID id : db.sql("select id from product_image where phash is null limit 500").query(UUID.class).list()) {
                Long hash = ImageHash.of(store.path(me.tenantId(), id, ImageStore.Variant.thumb));
                db.sql("update product_image set phash = ? where id = ?").params(hash == null ? 0L : hash, id).update();
            }
            return db.sql("""
                            select * from (
                              select distinct on (p.id) p.id, p.sku, p.title, p.stock_qty, i.id as image_id,
                                     bit_count(cast(i.phash # ? as bit(64))) as distance
                              from product_image i join product p on p.id = i.product_id
                              order by p.id, distance) best
                            where distance <= ? order by distance limit 10""")
                    .params(wanted, CLOSE_ENOUGH).query().listOfRows();
        });
    }
}
