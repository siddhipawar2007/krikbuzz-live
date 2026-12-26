package com.krikbuzz.simulator;

import com.krikbuzz.model.Ball;
import com.krikbuzz.model.ExtraType;
import java.time.Instant;
import java.util.List;

/**
 * Pure cricket scoring rules. The innings state is always rebuilt from stored balls,
 * so a restarted server continues exactly where the database says it was.
 */
public final class ScoringEngine {

    public record State(int runs, int wickets, int legalBalls, String striker, String nonStriker,
                        int battersUsed, String bowler) {
        public boolean isAllOut() { return wickets >= 10; }
    }

    private ScoringEngine() { }

    public static State start(Team batting, Team bowling) {
        return new State(0, 0, 0, batting.players().get(0), batting.players().get(1), 2, bowling.bowlerForOver(0));
    }

    public static State replay(List<Ball> balls, Team batting, Team bowling) {
        State state = start(batting, bowling);
        for (Ball b : balls) state = apply(state, b, batting, bowling);
        return state;
    }

    public static State apply(State s, Ball b, Team batting, Team bowling) {
        String striker = s.striker();
        String nonStriker = s.nonStriker();
        int used = s.battersUsed();
        int legal = s.legalBalls() + (b.legalDelivery() ? 1 : 0);
        int wickets = s.wickets() + (b.wicket() ? 1 : 0);

        // Penalty runs for wides and no-balls are not run, so they never change strike.
        int ran = b.runs() + (b.extrasType() == ExtraType.BYE || b.extrasType() == ExtraType.LEG_BYE ? b.extras() : 0);
        if (ran % 2 == 1) { String t = striker; striker = nonStriker; nonStriker = t; }

        if (b.wicket() && used < batting.players().size()) striker = batting.players().get(used++);

        String bowler = s.bowler();
        if (b.legalDelivery() && legal % 6 == 0) {
            String t = striker; striker = nonStriker; nonStriker = t;
            bowler = bowling.bowlerForOver(legal / 6);
        }
        return new State(s.runs() + b.totalRuns(), wickets, legal, striker, nonStriker, used, bowler);
    }

    public static Ball deliver(State s, DeliveryOutcome o, String matchId, int cycle, int innings, long seq, Instant now) {
        boolean legal = o.type().isLegal();
        return new Ball(null, matchId, cycle, innings, seq, s.legalBalls() / 6 + 1, s.legalBalls() % 6 + 1,
                s.striker(), s.nonStriker(), s.bowler(), o.batRuns(), o.extras(), o.type(), o.wicket(),
                o.dismissal(), legal, s.runs() + o.batRuns() + o.extras(), s.wickets() + (o.wicket() ? 1 : 0),
                null, now);
    }

    public static boolean inningsOver(State s, int maxOvers, Integer target) {
        return s.isAllOut() || s.legalBalls() >= maxOvers * 6 || (target != null && s.runs() >= target);
    }
}
