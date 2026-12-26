package com.krikbuzz.model;

import java.time.Instant;

public record ChatMessage(String id, String matchId, String userId, String username, String text, Instant createdAt) { }
