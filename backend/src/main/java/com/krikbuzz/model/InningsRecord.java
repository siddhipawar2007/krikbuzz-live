package com.krikbuzz.model;

import java.time.Instant;
import java.util.List;

/** Stored in the {@code innings} collection when an innings ends. */
public record InningsRecord(String id, String matchId, int cycle, int number, String battingTeam, int runs,
                            int wickets, int legalBalls, String topScorer, String bestBowling,
                            List<String> highlights, String summary, Instant createdAt) { }
