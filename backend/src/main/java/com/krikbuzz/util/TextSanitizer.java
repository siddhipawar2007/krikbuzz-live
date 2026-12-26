package com.krikbuzz.util;

public final class TextSanitizer {
    private TextSanitizer() { }

    /** Removes markup, control and invisible formatting characters. The UI still renders with textContent. */
    public static String clean(String input) {
        if (input == null) return "";
        return input.replaceAll("<[^>]*>", "")
                .replaceAll("[\\p{Cc}\\p{Cf}]", " ")
                .replaceAll("[<>]", "")
                .replaceAll("\\s+", " ")
                .strip();
    }
}
