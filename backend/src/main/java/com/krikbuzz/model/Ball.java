package com.krikbuzz.model;

import java.time.Instant;

/**
 * One delivery. {@code runs} is runs off the bat, {@code extras} is extra runs.
 * {@code score}/{@code wickets} are the innings totals after this delivery.
 * {@code cycle} counts restarts of the demo match, so history is never overwritten.
 */
public record Ball(String id, String matchId, int cycle, int innings, long seq, int over, int ball,
                   String batsman, String nonStriker, String bowler, int runs, int extras,
                   ExtraType extrasType, boolean wicket, String dismissal, boolean legalDelivery,
                   int score, int wickets, String commentary, Instant createdAt) {

    public int totalRuns() { return runs + extras; }

    public Ball withCommentary(String text) {
        return new Ball(id, matchId, cycle, innings, seq, over, ball, batsman, nonStriker, bowler, runs, extras,
                extrasType, wicket, dismissal, legalDelivery, score, wickets, text, createdAt);
    }
}
