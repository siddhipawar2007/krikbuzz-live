package com.krikbuzz.core;

import com.krikbuzz.model.Ball;
import com.krikbuzz.simulator.*;
import com.krikbuzz.websocket.BallStore;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

final class Fixtures {
    static final Team BAT = Team.NAGPUR;
    static final Team BOWL = Team.NASHIK;

    static List<Ball> play(DeliveryOutcome... outcomes) {
        List<Ball> balls = new ArrayList<>();
        ScoringEngine.State s = ScoringEngine.start(BAT, BOWL);
        for (DeliveryOutcome o : outcomes) {
            Ball b = ScoringEngine.deliver(s, o, "demo", 1, 1, balls.size() + 1, Instant.EPOCH);
            balls.add(b);
            s = ScoringEngine.apply(s, b, BAT, BOWL);
        }
        return balls;
    }

    static final class MemoryStore implements BallStore {
        final ConcurrentSkipListMap<Long, Ball> log = new ConcurrentSkipListMap<>();

        void save(Ball b) { log.put(b.seq(), b); }

        public List<Ball> after(String matchId, long since, int limit) {
            return log.tailMap(since, false).values().stream().limit(limit).toList();
        }

        public long latestSeq(String matchId) { return log.isEmpty() ? 0 : log.lastKey(); }
    }

    static Ball ball(long seq) {
        Ball b = play(DeliveryOutcome.runs(0)).get(0);
        return new Ball(null, "demo", 1, 1, seq, 1, 1, b.batsman(), b.nonStriker(), b.bowler(), 0, 0,
                b.extrasType(), false, null, true, 0, 0, null, Instant.EPOCH);
    }
}
