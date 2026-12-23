package metlibrary.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Small helper for amounts of money. Money is kept as BigDecimal, not double,
 * because double gives rounding errors (0.1 + 0.2 = 0.30000000000000004).
 */
public final class Money {

    private Money() {
        // utility class: no objects needed
    }

    /**
     * Formats an amount for the screen, e.g. 1.2 becomes "€1.20".
     *
     * @param amount the amount
     * @return the amount as text with the euro sign and two decimals
     */
    public static String format(BigDecimal amount) {
        return "\u20ac" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Reads an amount typed by the user. Accepts "1.20", "1,20" and "€1.20".
     *
     * @param text the typed amount
     * @return the amount with two decimals
     * @throws IllegalArgumentException if the text is not a number
     */
    public static BigDecimal parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Please type an amount (example: 1.20).");
        }
        try {
            String cleaned = text.trim().replace("\u20ac", "").replace(',', '.');
            return new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + text + "' is not a valid amount (example: 1.20).");
        }
    }
}