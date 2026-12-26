package com.krikbuzz.model;

import java.time.Instant;

public record User(String id, String name, String email, String password, Role role, Instant createdAt) { }
