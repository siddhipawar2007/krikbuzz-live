package com.krikbuzz.model;

import java.time.Instant;

public record PredictionResult(String id, String predictionId, String matchId, String userId, String username,
                               int cycle, int innings, int over, int actualRuns, String bucket, int points,
                               boolean correct, Instant createdAt) { }
