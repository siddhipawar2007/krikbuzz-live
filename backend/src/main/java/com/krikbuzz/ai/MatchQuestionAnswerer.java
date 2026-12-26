package com.krikbuzz.ai;

import com.krikbuzz.util.Scorecard;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Maps a question to a supported statistic and states the answer from verified data.
 * The user's text is only matched against patterns here and is never sent to the model,
 * which closes the prompt-injection path.
 */
public final class MatchQuestionAnswerer {

    public static final String UNAVAILABLE = "The match data does not contain the answer to that question.";

    private static final Pattern OUT_OF_SCOPE = Pattern.compile(
            "\\b(19|20)\\d\\d\\b|world cup|\\bipl\\b|career|last match|yesterday|tomorrow|who will|predict|weather|pitch");

    private MatchQuestionAnswerer() { }

    public static Optional<String> answer(String question, MatchFacts f) {
        String q = question.toLowerCase(Locale.ROOT);
        if (OUT_OF_SCOPE.matcher(q).find()) return Optional.empty();
        Scorecard c = f.current();

        if (has(q, "(previous|last) over")) {
            return f.previousOverNumber() == null ? Optional.empty()
                    : Optional.of("Over " + f.previousOverNumber() + " produced " + f.previousOverRuns() + " runs.");
        }
        if (has(q, "boundar")) {
            return c.batting().stream().max(Comparator.comparingInt(b -> b.fours() + b.sixes()))
                    .filter(b -> b.fours() + b.sixes() > 0)
                    .map(top -> {
                        int most = top.fours() + top.sixes();
                        String names = c.batting().stream().filter(b -> b.fours() + b.sixes() == most)
                                .map(b -> b.player() + " (" + b.fours() + " fours, " + b.sixes() + " sixes)")
                                .collect(Collectors.joining(" and "));
                        return "Most boundaries in this innings: " + names + ".";
                    });
        }
        if (has(q, "top scorer|highest scor|most runs|top batter|top batsman")) {
            return c.batting().stream().max(Comparator.comparingInt(Scorecard.Batter::runs))
                    .map(b -> b.player() + " is the top scorer of this innings with " + b.runs()
                            + " runs from " + b.balls() + " balls.");
        }
        if (has(q, "best bowl|most wickets|top bowler")) {
            return c.bowling().stream().filter(b -> b.wickets() > 0)
                    .max(Comparator.comparingInt(Scorecard.Bowler::wickets).thenComparing(b -> -b.runs()))
                    .map(b -> b.bowler() + " has the best figures: " + b.wickets() + " wickets for " + b.runs() + " runs.");
        }
        for (Scorecard.Batter b : c.batting()) {
            if (q.contains(b.player().toLowerCase(Locale.ROOT)) && has(q, "run|score")) {
                return Optional.of(b.player() + " has " + b.runs() + " runs from " + b.balls() + " balls ("
                        + b.dismissal() + ").");
            }
        }
        if (has(q, "run rate")) return Optional.of(f.battingTeam() + "'s current run rate is " + c.runRate() + ".");
        if (has(q, "wickets?\\b.*(fall|fell|down|lost)|how many wickets")) {
            return Optional.of(f.battingTeam() + " have lost " + c.wickets() + " wickets.");
        }
        if (has(q, "who.*(batting|on strike)|current (batter|batsman|batsmen)")) {
            return Optional.of(f.battingTeam() + " are batting. " + f.striker() + " is on strike with "
                    + f.nonStriker() + " at the other end.");
        }
        if (has(q, "who.*bowling|current bowler")) return Optional.of(f.bowler() + " is the current bowler.");
        if (has(q, "extras")) return Optional.of("There have been " + c.totalExtras() + " extras in this innings.");
        if (has(q, "target|need")) {
            return f.target() == null ? Optional.empty() : Optional.of(f.battingTeam() + " need "
                    + Math.max(0, f.target() - c.runs()) + " more runs to reach the target of " + f.target() + ".");
        }
        if (has(q, "\\bscore\\b")) {
            String now = f.battingTeam() + " are " + c.runs() + " for " + c.wickets() + " after " + c.overs() + " overs.";
            if (f.previous() != null) {
                now += " " + f.previousBattingTeam() + " made " + f.previous().runs() + " for " + f.previous().wickets() + ".";
            }
            return Optional.of(now);
        }
        return Optional.empty();
    }

    private static boolean has(String q, String regex) { return Pattern.compile(regex).matcher(q).find(); }
}
