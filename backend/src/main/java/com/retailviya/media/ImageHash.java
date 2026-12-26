package com.retailviya.media;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/** A 64-bit difference hash: near-identical pictures differ in few bits. It does not understand what is shown. */
final class ImageHash {
    private ImageHash() {
    }

    static Long of(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            BufferedImage source = ImageIO.read(in);
            if (source == null) {
                return null;
            }
            BufferedImage small = new BufferedImage(9, 8, BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D g = small.createGraphics();
            g.drawImage(source.getScaledInstance(9, 8, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.dispose();
            long hash = 0;
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    hash = hash << 1 | (small.getRaster().getSample(x, y, 0) > small.getRaster().getSample(x + 1, y, 0) ? 1 : 0);
                }
            }
            return hash;
        } catch (IOException e) {
            return null;
        }
    }
}
