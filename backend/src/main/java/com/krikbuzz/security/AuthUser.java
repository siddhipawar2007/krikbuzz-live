package com.krikbuzz.security;

/** The principal taken from a verified token. */
public record AuthUser(String id, String name, String role) { }
