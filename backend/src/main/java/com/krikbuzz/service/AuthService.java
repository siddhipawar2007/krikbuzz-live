package com.krikbuzz.service;

import com.krikbuzz.config.AppProperties;
import com.krikbuzz.dto.Requests;
import com.krikbuzz.dto.Responses;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.Role;
import com.krikbuzz.model.User;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.security.JwtService;
import com.krikbuzz.util.RateLimiter;
import com.krikbuzz.util.TextSanitizer;
import java.time.Clock;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Clock clock;
    private final RateLimiter loginLimiter = new RateLimiter(10, 60_000, System::currentTimeMillis);

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.clock = clock;
    }

    public Responses.Auth signup(Requests.Signup request) {
        return session(create(request.name(), request.email(), request.password(), Role.FAN));
    }

    public Responses.Auth login(Requests.Login request) {
        String email = normalise(request.email());
        if (!loginLimiter.tryAcquire(email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in a minute.");
        }
        User user = users.findByEmail(email)
                .filter(u -> encoder.matches(request.password(), u.password()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Wrong email or password"));
        return session(user);
    }

    /** Called only from the startup configuration, never from a request. */
    public void ensureAccount(String name, AppProperties.Admin credentials, Role role) {
        if (credentials.email() == null || credentials.email().isBlank()) return;
        if (credentials.password() == null || credentials.password().length() < 12) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least 12 characters");
        }
        if (users.findByEmail(normalise(credentials.email())).isEmpty()) {
            create(name, credentials.email(), credentials.password(), role);
        }
    }

    private User create(String name, String email, String password, Role role) {
        String cleanName = TextSanitizer.clean(name);
        if (cleanName.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required");
        try {
            return users.insert(new User(null, cleanName, normalise(email), encoder.encode(password), role, clock.instant()));
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "That email is already registered");
        }
    }

    private Responses.Auth session(User user) { return new Responses.Auth(jwt.issue(user), Responses.UserView.of(user)); }

    private static String normalise(String email) { return email.strip().toLowerCase(Locale.ROOT); }
}
