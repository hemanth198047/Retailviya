package com.retailviya.platform;

import java.util.List;
import java.util.stream.Collectors;

public final class Csv {
    private Csv() {
    }

    /** Quotes every cell and stops a spreadsheet from running a cell that looks like a formula. */
    public static String line(List<?> cells) {
        return cells.stream().map(c -> {
            String s = c == null ? "" : c.toString();
            if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
                s = "'" + s;
            }
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }).collect(Collectors.joining(",")) + "\r\n";
    }
}
