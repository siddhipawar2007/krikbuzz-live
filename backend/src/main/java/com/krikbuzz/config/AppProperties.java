package com.krikbuzz.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "krikbuzz")
public record AppProperties(Jwt jwt, Gemini gemini, Simulator simulator, Admin admin, String allowedOrigins) {

    public record Jwt(String secret, long expirationMinutes) { }

    public record Gemini(String apiKey, String model, int timeoutSeconds) { }

    public record Simulator(boolean enabled, long intervalMs, int oversPerInnings) { }

    public record Admin(String email, String password) { }
}
