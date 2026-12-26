package com.retailviya.channels;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One sales channel's product file: what it requires and how a product is written. A live connection would be a
 * further implementation; none exists until the platform has approved the business and issued credentials.
 */
enum ChannelAdapter {
    GOOGLE("Google Merchant Center", "in_stock", "out_of_stock", 150),
    META("Meta (Facebook and Instagram) catalogue", "in stock", "out of stock", 150);

    static final List<String> COLUMNS = List.of("id", "title", "description", "availability", "condition", "price", "link",
            "image_link", "brand", "gtin", "identifier_exists", "item_group_id");

    final String label;
    private final String inStock;
    private final String outOfStock;
    private final int maxTitle;

    ChannelAdapter(String label, String inStock, String outOfStock, int maxTitle) {
        this.label = label;
        this.inStock = inStock;
        this.outOfStock = outOfStock;
        this.maxTitle = maxTitle;
    }

    List<String> problems(Map<String, Object> p) {
        List<String> problems = new ArrayList<>();
        if (text(p, "title").length() > maxTitle) {
            problems.add("Name is longer than " + maxTitle + " characters");
        }
        if (text(p, "description").isBlank()) {
            problems.add("No description");
        }
        if (p.get("selling_price") == null) {
            problems.add("No price");
        }
        if (p.get("image_id") == null) {
            problems.add("No photograph that may be published");
        }
        // Meta will not accept an item without a brand or a manufacturer's code.
        if (this == META && text(p, "brand").isBlank() && gtin(p).isEmpty()) {
            problems.add("No brand or barcode");
        }
        return problems;
    }

    List<String> row(Map<String, Object> p, String currency, String link, String imageLink) {
        String gtin = gtin(p);
        String brand = text(p, "brand");
        return List.of(text(p, "sku"), text(p, "title"), text(p, "description"),
                ((Number) p.get("stock_qty")).intValue() > 0 ? inStock : outOfStock, "new",
                ((BigDecimal) p.get("selling_price")).setScale(2).toPlainString() + " " + currency, link, imageLink, brand, gtin,
                gtin.isEmpty() && brand.isBlank() ? "no" : "", text(p, "variant_group"));
    }

    /** A manufacturer barcode has 8, 12, 13 or 14 digits. Shop-made codes are not passed off as one. */
    private static String gtin(Map<String, Object> p) {
        String code = text(p, "barcode");
        return code.matches("\\d{8}|\\d{12,14}") && !code.startsWith("2") ? code : "";
    }

    private static String text(Map<String, Object> p, String key) {
        Object value = p.get(key);
        return value == null ? "" : value.toString();
    }
}
