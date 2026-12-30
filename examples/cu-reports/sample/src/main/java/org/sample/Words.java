package org.sample;

import java.util.Locale;

/** Small text helpers: half of them tested. */
public final class Words {

    private Words() {
    }

    public static String capitalize(String word) {
        if (word == null || word.isEmpty()) {
            return word;
        }
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }

    public static int count(String text) {
        String trimmed = text.strip();
        return trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
    }

    /** not tested */
    public static String reverse(String text) {
        return new StringBuilder(text).reverse().toString();
    }

    /** not tested */
    public static boolean isPalindrome(String text) {
        String letters = text.replaceAll("[^\\p{L}]", "").toLowerCase(Locale.ROOT);
        return letters.contentEquals(new StringBuilder(letters).reverse());
    }
}
