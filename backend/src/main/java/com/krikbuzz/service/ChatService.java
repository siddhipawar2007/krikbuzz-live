package com.krikbuzz.service;

import com.krikbuzz.ai.AiService;
import com.krikbuzz.ai.ModerationPolicy;
import com.krikbuzz.dto.Responses;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.ChatMessage;
import com.krikbuzz.repository.ContentRepository;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.util.RateLimiter;
import com.krikbuzz.util.TextSanitizer;
import java.time.Clock;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private final ContentRepository content;
    private final MatchService matches;
    private final AiService ai;
    private final MatchBroadcaster broadcaster;
    private final Clock clock;
    private final RateLimiter limiter = new RateLimiter(5, 10_000, System::currentTimeMillis);

    public ChatService(ContentRepository content, MatchService matches, AiService ai,
                       MatchBroadcaster broadcaster, Clock clock) {
        this.content = content;
        this.matches = matches;
        this.ai = ai;
        this.broadcaster = broadcaster;
        this.clock = clock;
    }

    public Responses.ChatView post(String matchId, AuthUser user, String raw) {
        matches.require(matchId);
        // Counted before moderation, so rejected messages cannot be used to flood the AI.
        if (!limiter.tryAcquire(user.id())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Limit is 5 messages in 10 seconds");
        }
        String text = TextSanitizer.clean(raw);
        if (text.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Message is empty");
        switch (ModerationPolicy.decide(text, ai::isSafe)) {
            case BLOCK -> throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Message rejected: it looks abusive or harmful");
            case UNAVAILABLE -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Moderation is unavailable, so only simple cheers such as \"Great shot!\" are accepted right now");
            case ALLOW -> { }
        }
        Responses.ChatView view = Responses.ChatView.of(content.saveChat(
                new ChatMessage(null, matchId, user.id(), user.name(), text, clock.instant())));
        broadcaster.event(matchId, "chat", view);
        return view;
    }

    public List<Responses.ChatView> history(String matchId, int page, int size) {
        matches.require(matchId);
        return content.chat(matchId, Math.max(0, page), Math.min(Math.max(size, 1), 100))
                .stream().map(Responses.ChatView::of).toList();
    }

    @Scheduled(fixedDelay = 60_000)
    void purge() { limiter.purge(); }
}
