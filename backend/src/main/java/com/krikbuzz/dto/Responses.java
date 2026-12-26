package com.krikbuzz.dto;

import com.krikbuzz.model.Ball;
import com.krikbuzz.model.ChatMessage;
import com.krikbuzz.model.Match;
import com.krikbuzz.model.User;
import com.krikbuzz.util.Scorecard;
import java.time.Instant;
import java.util.List;

public final class Responses {
    private Responses() { }

    public record UserView(String id, String name, String email, String role) {
        public static UserView of(User u) { return new UserView(u.id(), u.name(), u.email(), u.role().name()); }
    }

    public record Auth(String token, UserView user) { }

    public record Balls(List<Ball> balls) { }

    public record Answer(String answer) { }

    /** Chat as shown to the public: no user id. */
    public record ChatView(String id, String username, String text, Instant createdAt) {
        public static ChatView of(ChatMessage m) { return new ChatView(m.id(), m.username(), m.text(), m.createdAt()); }
    }

    public record Scoreboard(Match match, String battingTeam, String bowlingTeam, Scorecard current,
                             Scorecard previous, String striker, String nonStriker, String bowler,
                             List<Ball> recent, int openOver, int maxOvers) { }
}
