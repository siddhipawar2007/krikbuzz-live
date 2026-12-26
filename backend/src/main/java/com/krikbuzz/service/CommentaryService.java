package com.krikbuzz.service;

import com.krikbuzz.ai.AiService;
import com.krikbuzz.ai.CommentaryFallback;
import com.krikbuzz.model.Ball;
import com.krikbuzz.model.Commentary;
import com.krikbuzz.model.InningsRecord;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.ContentRepository;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

@Service
public class CommentaryService {
    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private final AiService ai;
    private final BallRepository balls;
    private final ContentRepository content;
    private final MatchBroadcaster broadcaster;
    private final ThreadPoolTaskExecutor aiExecutor;
    private final Clock clock;

    public CommentaryService(AiService ai, BallRepository balls, ContentRepository content,
                             MatchBroadcaster broadcaster, ThreadPoolTaskExecutor aiExecutor, Clock clock) {
        this.ai = ai;
        this.balls = balls;
        this.content = content;
        this.broadcaster = broadcaster;
        this.aiExecutor = aiExecutor;
        this.clock = clock;
    }

    /** Never blocks the simulator. */
    public void generate(Ball ball) {
        String fallback = CommentaryFallback.line(ball);
        try {
            aiExecutor.execute(() -> {
                Optional<String> generated = ai.rephrase("Write one short, lively line about this delivery.", fallback, 200);
                store(ball, generated.orElse(fallback), generated.isPresent() ? "gemini" : "rules");
            });
        } catch (TaskRejectedException busy) {
            store(ball, fallback, "rules");
        }
    }

    public void summarise(InningsRecord r) {
        try {
            aiExecutor.execute(() -> ai.rephrase("Write a short innings summary.", r.summary(), 500)
                    .ifPresent(text -> content.setSummary(r.matchId(), r.cycle(), r.number(), text)));
        } catch (TaskRejectedException busy) {
            log.debug("Keeping the rule-based innings summary");
        }
    }

    private void store(Ball ball, String text, String source) {
        try {
            balls.setCommentary(ball.matchId(), ball.seq(), text);
            content.saveCommentary(new Commentary(null, ball.matchId(), ball.seq(), text, source, clock.instant()));
            broadcaster.event(ball.matchId(), "commentary", Map.of("seq", ball.seq(), "text", text));
        } catch (RuntimeException e) {
            log.warn("Could not store commentary for ball {}", ball.seq(), e);
        }
    }
}
