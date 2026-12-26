package com.retailviya.media;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.ExifIFD0Directory;

import org.springframework.stereotype.Component;

import com.retailviya.platform.ApiException;
import com.retailviya.platform.AppProperties;

/**
 * Local-disk image storage. The original upload is kept untouched and never served; what is served are
 * re-encoded copies, which carry no EXIF data (and so no camera location).
 */
@Component
public class ImageStore {
    public enum Variant { original, display, thumb, cutout, cutoutthumb, transparent }

    public record Stored(String contentType, int width, int height) {
    }

    private static final long MAX_PIXELS = 40_000_000;
    private final Path root;

    ImageStore(AppProperties props) {
        this.root = Path.of(props.storageDir()).toAbsolutePath().normalize();
    }

    public Path path(UUID tenantId, UUID imageId, Variant variant) {
        String extension = switch (variant) {
            case original -> ".bin";
            case transparent -> ".png";
            default -> ".jpg";
        };
        return root.resolve(tenantId.toString()).resolve(imageId + "-" + variant.name() + extension);
    }

    public Stored save(UUID tenantId, UUID imageId, byte[] bytes) {
        try {
            String type;
            BufferedImage source;
            try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(in);
                if (!readers.hasNext()) {
                    throw ApiException.badRequest("Only JPEG and PNG photographs are accepted.");
                }
                ImageReader reader = readers.next();
                try {
                    String format = reader.getFormatName().toLowerCase();
                    if (!format.equals("jpeg") && !format.equals("png")) {
                        throw ApiException.badRequest("Only JPEG and PNG photographs are accepted.");
                    }
                    type = "image/" + format;
                    reader.setInput(in);
                    // Check the declared size before decoding, so a small file cannot exhaust memory.
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                        throw ApiException.badRequest("The photograph is too large (over 40 megapixels).");
                    }
                    source = reader.read(0);
                } finally {
                    reader.dispose();
                }
            }
            BufferedImage display = render(source, orientation(bytes), 1600);
            Files.createDirectories(path(tenantId, imageId, Variant.original).getParent());
            Files.write(path(tenantId, imageId, Variant.original), bytes);
            ImageIO.write(display, "jpg", path(tenantId, imageId, Variant.display).toFile());
            ImageIO.write(render(display, 1, 360), "jpg", path(tenantId, imageId, Variant.thumb).toFile());
            return new Stored(type, source.getWidth(), source.getHeight());
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            delete(tenantId, imageId);
            if (e instanceof UncheckedIOException u) {
                throw u;
            }
            throw ApiException.badRequest("The photograph could not be read.");
        }
    }

    /** Stores a background-removed copy: the transparent original from the worker and white-background versions. */
    public void saveCutout(UUID tenantId, UUID imageId, byte[] png) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw ApiException.badRequest("The cut-out is not an image.");
            }
            ImageReader reader = readers.next();
            BufferedImage source;
            try {
                reader.setInput(in);
                if (!reader.getFormatName().equalsIgnoreCase("png") || (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw ApiException.badRequest("The cut-out must be a PNG under 40 megapixels.");
                }
                source = reader.read(0);
            } finally {
                reader.dispose();
            }
            Files.createDirectories(path(tenantId, imageId, Variant.cutout).getParent());
            Files.write(path(tenantId, imageId, Variant.transparent), png);
            BufferedImage white = render(source, 1, 1600);
            ImageIO.write(white, "jpg", path(tenantId, imageId, Variant.cutout).toFile());
            ImageIO.write(render(white, 1, 360), "jpg", path(tenantId, imageId, Variant.cutoutthumb).toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void delete(UUID tenantId, UUID imageId) {
        for (Variant v : Variant.values()) {
            try {
                Files.deleteIfExists(path(tenantId, imageId, v));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static int orientation(byte[] bytes) {
        try {
            var dir = ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes))
                    .getFirstDirectoryOfType(ExifIFD0Directory.class);
            return dir != null && dir.containsTag(ExifIFD0Directory.TAG_ORIENTATION)
                    ? dir.getInt(ExifIFD0Directory.TAG_ORIENTATION) : 1;
        } catch (Exception e) {
            return 1;
        }
    }

    /** Applies the EXIF orientation and scales so the longest side is at most {@code max}. */
    static BufferedImage render(BufferedImage src, int orientation, int max) {
        double scale = Math.min(1.0, (double) max / Math.max(src.getWidth(), src.getHeight()));
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));
        boolean swap = orientation >= 5 && orientation <= 8;
        BufferedImage out = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        AffineTransform t = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.transform(t);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }
}
