package com.krikbuzz.model;

import java.time.Instant;

public record Commentary(String id, String matchId, long seq, String text, String source, Instant createdAt) { }
