package com.krikbuzz.ai;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Local block list first, then the AI verdict. If the AI is unavailable, only messages made
 * entirely of known-safe cheering words are accepted; anything else is held back.
 */
public final class ModerationPolicy {

    public enum Decision { ALLOW, BLOCK, UNAVAILABLE }

    private static final Pattern BLOCKED = Pattern.compile(
            "\\b(idiot|stupid|moron|loser|hate you|kill|die|trash|scum)\\w*|https?://|www\\.", Pattern.CASE_INSENSITIVE);

    private static final Set<String> SAFE = Set.of(("great good nice brilliant amazing awesome superb what a the "
            + "shot six four wicket catch bowling batting ball over runs run win well played go come on let's "
            + "lets team nagpur nashik strikers warriors wow yes huge massive cover drive yorker century fifty "
            + "match this that is was so very").split(" "));

    private ModerationPolicy() { }

    /** @param aiSaysSafe returns empty when the AI call failed or gave an unclear verdict */
    public static Decision decide(String text, Function<String, Optional<Boolean>> aiSaysSafe) {
        if (BLOCKED.matcher(text).find()) return Decision.BLOCK;
        Optional<Boolean> verdict = aiSaysSafe.apply(text);
        if (verdict.isPresent()) return verdict.get() ? Decision.ALLOW : Decision.BLOCK;
        String[] words = text.toLowerCase(Locale.ROOT).split("[^a-z']+");
        boolean allSafe = words.length > 0 && Arrays.stream(words).filter(w -> !w.isEmpty()).allMatch(SAFE::contains)
                && text.matches("[A-Za-z0-9' !?.,]+");
        return allSafe ? Decision.ALLOW : Decision.UNAVAILABLE;
    }
}
