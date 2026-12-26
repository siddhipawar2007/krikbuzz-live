package com.krikbuzz.security;

import com.krikbuzz.config.AppProperties;
import com.krikbuzz.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey key;
    private final Duration lifetime;
    private final Clock clock;

    public JwtService(AppProperties props, Clock clock) {
        String secret = props.jwt().secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be set to at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.lifetime = Duration.ofMinutes(props.jwt().expirationMinutes());
        this.clock = clock;
    }

    public String issue(User user) {
        Date now = Date.from(clock.instant());
        return Jwts.builder().subject(user.id()).claim("name", user.name()).claim("role", user.role().name())
                .issuedAt(now).expiration(Date.from(clock.instant().plus(lifetime))).signWith(key).compact();
    }

    public Optional<AuthUser> verify(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(key).clock(() -> Date.from(clock.instant())).build()
                    .parseSignedClaims(token).getPayload();
            return Optional.of(new AuthUser(c.getSubject(), c.get("name", String.class), c.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
