package com.retailviya.catalog;

/** Check-digit validation for retail barcodes. Other formats (Code 128, supplier codes) are accepted as text. */
public final class Barcodes {
    private Barcodes() {
    }

    /** False only for an all-digit code of GTIN length (8, 12, 13) whose check digit is wrong. */
    public static boolean checksumOk(String code) {
        if (code == null || !code.matches("\\d{8}|\\d{12}|\\d{13}")) {
            return true;
        }
        int sum = 0;
        for (int i = code.length() - 2, weight = 3; i >= 0; i--, weight = 4 - weight) {
            sum += (code.charAt(i) - '0') * weight;
        }
        return (10 - sum % 10) % 10 == code.charAt(code.length() - 1) - '0';
    }
}
