package com.krikbuzz.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.krikbuzz.ai.AiService;
import com.krikbuzz.config.AppProperties;
import com.krikbuzz.dto.Requests;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.security.JwtService;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class ServiceTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final AppProperties props = new AppProperties(
            new AppProperties.Jwt("test-only-secret-test-only-secret-32", 60), null,
            new AppProperties.Simulator(false, 2500, 20), null, "");
    private final AuthUser fan = new AuthUser("u1", "Fan", "FAN");

    private Match liveMatch(long lockedThrough) {
        return new Match("demo", "A", "B", "LIVE", 1, 1, 0, 0, 0, "0.0", 0, lockedThrough, null, null, clock.instant());
    }

    @Test void signupHashesPasswordAndForcesFanRole() {
        var users = mock(UserRepository.class);
        when(users.insert(any())).thenAnswer(i -> {
            User u = i.getArgument(0);
            return new User("u1", u.name(), u.email(), u.password(), u.role(), u.createdAt());
        });
        var jwt = new JwtService(props, clock);
        var service = new AuthService(users, new BCryptPasswordEncoder(), jwt, clock);
        var auth = service.signup(new Requests.Signup("Test", "Test@Example.com", "password123"));
        assertEquals("FAN", auth.user().role());
        assertEquals("test@example.com", auth.user().email());
        verify(users).insert(argThat(u -> !u.password().equals("password123") && u.password().startsWith("$2")));
        assertEquals("u1", jwt.verify(auth.token()).orElseThrow().id());
        assertTrue(jwt.verify(auth.token() + "x").isEmpty());
    }

    @Test void expiredTokenIsRejected() {
        var user = new User("u1", "n", "e", "p", Role.FAN, clock.instant());
        String token = new JwtService(props, clock).issue(user);
        var later = Clock.offset(clock, Duration.ofHours(2));
        assertTrue(new JwtService(props, later).verify(token).isEmpty());
    }

    @Test void startedOverIsLocked() {
        var matches = mock(MatchService.class);
        var repo = mock(PredictionRepository.class);
        when(matches.require("demo")).thenReturn(liveMatch(Match.overKey(1, 1, 5)));
        var service = new PredictionService(repo, matches, props, clock);
        var error = assertThrows(ApiException.class,
                () -> service.submit("demo", fan, new Requests.PredictionRequest(1, 5, "6-10")));
        assertEquals(HttpStatus.CONFLICT, error.status());
        verifyNoInteractions(repo);
    }

    @Test void overThatStartsDuringSubmissionIsRolledBack() {
        var matches = mock(MatchService.class);
        var repo = mock(PredictionRepository.class);
        when(matches.require("demo")).thenReturn(liveMatch(Match.overKey(1, 1, 4)), liveMatch(Match.overKey(1, 1, 5)));
        when(repo.insert(any())).thenReturn(new Prediction("p1", "demo", "u1", "Fan", 1, 1, 5, "6-10", 0, "PENDING", clock.instant()));
        var service = new PredictionService(repo, matches, props, clock);
        assertThrows(ApiException.class, () -> service.submit("demo", fan, new Requests.PredictionRequest(1, 5, "6-10")));
        verify(repo).delete("p1");
    }

    @Test void abusiveChatIs422AndNotStored() {
        var content = mock(ContentRepository.class);
        var ai = mock(AiService.class);
        var service = new ChatService(content, mock(MatchService.class), ai, mock(MatchBroadcaster.class), clock);
        var error = assertThrows(ApiException.class, () -> service.post("demo", fan, "you idiot"));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.status());
        verifyNoInteractions(content);
    }

    @Test void sixthMessageIsRateLimitedAndGoodOnesArePersisted() {
        var content = mock(ContentRepository.class);
        var ai = mock(AiService.class);
        when(ai.isSafe(any())).thenReturn(Optional.of(true));
        when(content.saveChat(any())).thenAnswer(i -> i.getArgument(0));
        var service = new ChatService(content, mock(MatchService.class), ai, mock(MatchBroadcaster.class), clock);
        for (int i = 0; i < 5; i++) service.post("demo", fan, "Great shot!");
        var error = assertThrows(ApiException.class, () -> service.post("demo", fan, "Great shot!"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.status());
        verify(content, times(5)).saveChat(any());
    }
}
