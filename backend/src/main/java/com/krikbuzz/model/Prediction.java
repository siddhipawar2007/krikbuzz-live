package com.krikbuzz.model;

import java.time.Instant;

public record Prediction(String id, String matchId, String userId, String username, int cycle, int innings,
                         int over, String bucket, int points, String status, Instant createdAt) { }
