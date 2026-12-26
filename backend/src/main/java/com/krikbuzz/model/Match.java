package com.krikbuzz.model;

import java.time.Instant;

/** {@code lockedThrough} is the highest (cycle, innings, over) key that has started. */
public record Match(String id, String teamA, String teamB, String status, int cycle, int currentInnings,
                    int currentScore, int wickets, int legalBalls, String currentOver, double currentRunRate,
                    long lockedThrough, Integer target, String result, Instant createdAt) {

    public static long overKey(int cycle, int innings, int over) { return cycle * 10_000L + innings * 100L + over; }
}
