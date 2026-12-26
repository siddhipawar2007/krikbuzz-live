package com.krikbuzz.websocket;

import com.krikbuzz.model.Ball;
import java.util.List;

/** Durable event log. Sequence numbers are contiguous per match. */
public interface BallStore {
    /** Balls with seq greater than {@code since}, ascending. */
    List<Ball> after(String matchId, long since, int limit);

    long latestSeq(String matchId);
}
