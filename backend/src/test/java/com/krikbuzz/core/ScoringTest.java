package com.krikbuzz.core;

import static com.krikbuzz.core.Fixtures.*;
import static com.krikbuzz.simulator.DeliveryOutcome.*;
import static org.junit.jupiter.api.Assertions.*;

import com.krikbuzz.model.Ball;
import com.krikbuzz.simulator.*;
import com.krikbuzz.util.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ScoringTest {

    private static ScoringEngine.State state(DeliveryOutcome... o) {
        return ScoringEngine.replay(play(o), BAT, BOWL);
    }

    @Test void singleRotatesStrike() {
        var s = state(runs(1));
        assertEquals(1, s.runs());
        assertEquals(BAT.players().get(1), s.striker());
    }

    @Test void boundariesAndSixesAreCounted() {
        var card = Scorecard.from(play(runs(4), runs(6), runs(2), runs(3)));
        assertEquals(15, card.runs());
        assertEquals(1, card.fours());
        assertEquals(1, card.sixes());
    }

    @Test void wicketBringsNextBatter() {
        var s = state(wicket("bowled"));
        assertEquals(1, s.wickets());
        assertEquals(BAT.players().get(2), s.striker());
        assertEquals(1, s.legalBalls());
    }

    @Test void wideAndNoBallAreNotLegal() {
        var balls = play(wide(), noBall(4));
        var card = Scorecard.from(balls);
        assertEquals(0, card.legalBalls());
        assertEquals(6, card.runs());
        assertEquals(2, card.totalExtras());
        // the batter faces a no-ball but not a wide
        assertEquals(1, card.batting().get(0).balls());
        assertEquals(6, card.bowling().get(0).runs());
    }

    @Test void byesAreLegalAndNotChargedToBowler() {
        var card = Scorecard.from(play(bye(1), legBye(1)));
        assertEquals(2, card.legalBalls());
        assertEquals(2, card.totalExtras());
        assertEquals(0, card.bowling().get(0).runs());
    }

    @Test void oversUseLegalBallsOnly() {
        var balls = play(runs(0), wide(), runs(0), runs(0), noBall(0), runs(0), runs(0), runs(0), runs(0));
        var s = ScoringEngine.replay(balls, BAT, BOWL);
        assertEquals("1.1", Overs.format(s.legalBalls()));
        assertEquals(1, balls.get(7).over());
        assertEquals(2, balls.get(8).over());
        assertNotEquals(balls.get(7).bowler(), balls.get(8).bowler());
    }

    @Test void maidenAndRunRate() {
        var card = Scorecard.from(play(runs(0), runs(0), runs(0), runs(0), runs(0), runs(0)));
        assertEquals(1, card.bowling().get(0).maidens());
        assertEquals(9.0, Overs.perOver(9, 6));
        assertEquals(0.0, Overs.perOver(0, 0));
    }

    @Test void inningsEndConditions() {
        var tenOut = new DeliveryOutcome[10];
        Arrays.fill(tenOut, wicket("lbw"));
        assertTrue(ScoringEngine.inningsOver(state(tenOut), 20, null));
        assertTrue(ScoringEngine.inningsOver(state(runs(4)), 20, 4));
        assertFalse(ScoringEngine.inningsOver(state(runs(4)), 20, 5));
    }

    @Test void thousandRandomInningsStayConsistent() {
        var generator = new OutcomeGenerator(new Random(7));
        for (int i = 0; i < 1000; i++) {
            List<Ball> balls = new ArrayList<>();
            var s = ScoringEngine.start(BAT, BOWL);
            while (!ScoringEngine.inningsOver(s, 20, null)) {
                Ball b = ScoringEngine.deliver(s, generator.next(), "demo", 1, 1, balls.size() + 1, java.time.Instant.EPOCH);
                balls.add(b);
                s = ScoringEngine.apply(s, b, BAT, BOWL);
                assertNotEquals(s.striker(), s.nonStriker());
            }
            var card = Scorecard.from(balls);
            assertEquals(s.runs(), card.runs());
            assertEquals(s.wickets(), card.wickets());
            assertEquals(s.legalBalls(), card.legalBalls());
            assertEquals(card.runs(), card.batting().stream().mapToInt(Scorecard.Batter::runs).sum() + card.totalExtras());
            int byes = card.extras().get("BYE") + card.extras().get("LEG_BYE");
            assertEquals(card.runs() - byes, card.bowling().stream().mapToInt(Scorecard.Bowler::runs).sum());
            assertTrue(card.legalBalls() <= 120 && card.wickets() <= 10);
        }
    }
}
