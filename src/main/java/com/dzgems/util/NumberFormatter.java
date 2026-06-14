package com.dzgems.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Utility class for formatting numbers into human-readable strings.
 * Uses comma-separated formatting (e.g., {@code 1,000,000}).
 */
public final class NumberFormatter {

    private static final DecimalFormat FORMATTER;

    static {
        // Use US locale to ensure comma as grouping separator regardless of server locale
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        FORMATTER = new DecimalFormat("#,##0", symbols);
    }

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private NumberFormatter() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Formats a number with comma-separated thousands.
     *
     * <p>Examples:</p>
     * <ul>
     *   <li>{@code format(1000)} returns {@code "1,000"}</li>
     *   <li>{@code format(1000000)} returns {@code "1,000,000"}</li>
     *   <li>{@code format(42)} returns {@code "42"}</li>
     *   <li>{@code format(-500)} returns {@code "-500"}</li>
     * </ul>
     *
     * @param number the number to format
     * @return the formatted string with comma separators
     */
    public static String format(long number) {
        return FORMATTER.format(number);
    }
}
