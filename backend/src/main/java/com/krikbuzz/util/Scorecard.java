package com.krikbuzz.util;

import com.krikbuzz.model.Ball;
import com.krikbuzz.model.ExtraType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every statistic shown anywhere is derived here from the stored balls of one innings. */
public record Scorecard(int runs, int wickets, int legalBalls, String overs, double runRate,
                        Map<String, Integer> extras, int totalExtras, int fours, int sixes,
                        List<Batter> batting, List<Bowler> bowling) {

    public record Batter(String player, int runs, int balls, int fours, int sixes, double strikeRate,
                         boolean out, String dismissal) { }

    public record Bowler(String bowler, String overs, int maidens, int runs, int wickets, double economy) { }

    private static final class Bat { int runs, balls, fours, sixes; String dismissal; }
    private static final class Bowl { int balls, maidens, runs, wickets; }

    public static Scorecard from(List<Ball> balls) {
        Map<String, Bat> bats = new LinkedHashMap<>();
        Map<String, Bowl> bowls = new LinkedHashMap<>();
        Map<String, Integer> extras = new LinkedHashMap<>();
        for (ExtraType t : ExtraType.values()) if (t != ExtraType.NONE) extras.put(t.name(), 0);
        // over number -> {legal balls, runs charged to the bowler}
        Map<Integer, int[]> overs = new LinkedHashMap<>();
        Map<Integer, String> overBowler = new LinkedHashMap<>();
        int runs = 0, wickets = 0, legal = 0, extraTotal = 0, fours = 0, sixes = 0;

        for (Ball b : balls) {
            Bat bat = bats.computeIfAbsent(b.batsman(), k -> new Bat());
            bats.computeIfAbsent(b.nonStriker(), k -> new Bat());
            Bowl bowl = bowls.computeIfAbsent(b.bowler(), k -> new Bowl());

            bat.runs += b.runs();
            if (b.extrasType() != ExtraType.WIDE) bat.balls++;
            if (b.runs() == 4) { bat.fours++; fours++; }
            if (b.runs() == 6) { bat.sixes++; sixes++; }
            if (b.wicket()) { bat.dismissal = b.dismissal() + " b " + b.bowler(); bowl.wickets++; wickets++; }

            boolean notCharged = b.extrasType() == ExtraType.BYE || b.extrasType() == ExtraType.LEG_BYE;
            int charged = b.runs() + (notCharged ? 0 : b.extras());
            bowl.runs += charged;
            if (b.legalDelivery()) { bowl.balls++; legal++; }
            if (b.extrasType() != ExtraType.NONE) extras.merge(b.extrasType().name(), b.extras(), Integer::sum);

            int[] over = overs.computeIfAbsent(b.over(), k -> new int[2]);
            over[0] += b.legalDelivery() ? 1 : 0;
            over[1] += charged;
            overBowler.put(b.over(), b.bowler());

            runs += b.totalRuns();
            extraTotal += b.extras();
        }
        overs.forEach((n, o) -> { if (o[0] == 6 && o[1] == 0) bowls.get(overBowler.get(n)).maidens++; });

        List<Batter> batting = new ArrayList<>();
        bats.forEach((name, b) -> batting.add(new Batter(name, b.runs, b.balls, b.fours, b.sixes,
                b.balls == 0 ? 0 : Math.round(b.runs * 10000.0 / b.balls) / 100.0,
                b.dismissal != null, b.dismissal == null ? "not out" : b.dismissal)));
        List<Bowler> bowling = new ArrayList<>();
        bowls.forEach((name, b) -> bowling.add(new Bowler(name, Overs.format(b.balls), b.maidens, b.runs,
                b.wickets, Overs.perOver(b.runs, b.balls))));
        return new Scorecard(runs, wickets, legal, Overs.format(legal), Overs.perOver(runs, legal), extras,
                extraTotal, fours, sixes, batting, bowling);
    }
}
