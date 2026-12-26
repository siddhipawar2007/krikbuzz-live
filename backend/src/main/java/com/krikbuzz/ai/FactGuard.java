package com.krikbuzz.ai;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Rejects generated text that contains a number or squad name that is not in the verified facts. */
public final class FactGuard {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final List<String> WORDS = List.of("zero", "one", "two", "three", "four", "five", "six",
            "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
            "seventeen", "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "hundred");
    private static final List<String> VALUES = List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10",
            "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "30", "40", "50", "100");

    private FactGuard() { }

    public static boolean isGrounded(String generated, String facts, Collection<String> knownNames) {
        if (generated == null || generated.isBlank()) return false;
        if (!numbers(facts).containsAll(numbers(generated))) return false;
        String out = generated.toLowerCase(Locale.ROOT);
        String source = facts.toLowerCase(Locale.ROOT);
        return knownNames.stream().allMatch(name -> {
            for (String part : name.toLowerCase(Locale.ROOT).split(" ")) {
                if (mentions(out, part) && !mentions(source, part)) return false;
            }
            return true;
        });
    }

    private static boolean mentions(String text, String word) {
        return Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(text).find();
    }

    private static Set<String> numbers(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        for (int i = 0; i < WORDS.size(); i++) t = t.replaceAll("\\b" + WORDS.get(i) + "s?\\b", VALUES.get(i));
        Matcher m = NUMBER.matcher(t);
        return m.results().map(r -> r.group()).collect(Collectors.toSet());
    }
}
