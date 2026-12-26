package com.krikbuzz.service;

import com.krikbuzz.ai.AiService;
import com.krikbuzz.ai.MatchQuestionAnswerer;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.util.RateLimiter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AskService {
    private final MatchService matches;
    private final AiService ai;
    private final RateLimiter limiter = new RateLimiter(10, 60_000, System::currentTimeMillis);

    public AskService(MatchService matches, AiService ai) {
        this.matches = matches;
        this.ai = ai;
    }

    public String ask(String matchId, AuthUser user, String question) {
        if (!limiter.tryAcquire(user.id())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Limit is 10 questions a minute");
        }
        if ("UPCOMING".equals(matches.require(matchId).status())) return MatchQuestionAnswerer.UNAVAILABLE;
        return MatchQuestionAnswerer.answer(question, matches.facts(matchId))
                .map(verified -> ai.rephrase("Restate this answer in one or two sentences.", verified, 400).orElse(verified))
                .orElse(MatchQuestionAnswerer.UNAVAILABLE);
    }
}
