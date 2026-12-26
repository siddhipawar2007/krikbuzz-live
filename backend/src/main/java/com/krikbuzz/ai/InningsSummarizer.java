package com.krikbuzz.ai;

import com.krikbuzz.model.InningsRecord;
import com.krikbuzz.util.Scorecard;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** All numbers come from the scorecard. The model may only rephrase {@code summary}. */
public final class InningsSummarizer {
    private InningsSummarizer() { }

    public static InningsRecord summarise(String matchId, int cycle, int number, String team, Scorecard c, Instant now) {
        String top = c.batting().stream().max(Comparator.comparingInt(Scorecard.Batter::runs))
                .map(b -> b.player() + " " + b.runs() + " (" + b.balls() + ")").orElse("none");
        String best = c.bowling().stream()
                .max(Comparator.comparingInt(Scorecard.Bowler::wickets).thenComparing(b -> -b.runs()))
                .map(b -> b.bowler() + " " + b.wickets() + "/" + b.runs()).orElse("none");
        List<String> highlights = List.of("Top score: " + top, "Best bowling: " + best,
                "Boundaries: " + c.fours() + " fours and " + c.sixes() + " sixes");
        String summary = team + " scored " + c.runs() + "/" + c.wickets() + " in " + c.overs() + " overs at "
                + c.runRate() + " an over. " + top + " led the batting and " + best + " led the bowling.";
        return new InningsRecord(null, matchId, cycle, number, team, c.runs(), c.wickets(), c.legalBalls(),
                top, best, highlights, summary, now);
    }
}
