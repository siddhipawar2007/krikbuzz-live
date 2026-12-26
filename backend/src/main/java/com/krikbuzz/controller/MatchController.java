package com.krikbuzz.controller;

import com.krikbuzz.dto.Requests;
import com.krikbuzz.dto.Responses;
import com.krikbuzz.model.Ball;
import com.krikbuzz.model.InningsRecord;
import com.krikbuzz.model.Match;
import com.krikbuzz.model.Prediction;
import com.krikbuzz.repository.ContentRepository;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.AskService;
import com.krikbuzz.service.ChatService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.simulator.CricketSimulatorService;
import com.krikbuzz.util.LeaderboardCalculator;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MatchController {
    private final MatchService matches;
    private final PredictionService predictions;
    private final ChatService chat;
    private final AskService ask;
    private final ContentRepository content;
    private final CricketSimulatorService simulator;

    public MatchController(MatchService matches, PredictionService predictions, ChatService chat, AskService ask,
                           ContentRepository content, CricketSimulatorService simulator) {
        this.matches = matches;
        this.predictions = predictions;
        this.chat = chat;
        this.ask = ask;
        this.content = content;
        this.simulator = simulator;
    }

    @GetMapping("/api/health")
    public Map<String, String> health() { return Map.of("status", "ok"); }

    @GetMapping("/api/matches")
    public List<Match> all() { return matches.all(); }

    @GetMapping("/api/matches/{id}")
    public Responses.Scoreboard one(@PathVariable String id) { return matches.scoreboard(id); }

    @GetMapping("/api/matches/{id}/balls")
    public Responses.Balls balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since,
                                 @RequestParam(defaultValue = "5000") int limit) {
        List<Ball> list = matches.ballsSince(id, since, limit);
        return new Responses.Balls(list);
    }

    /** Innings summaries, newest first. */
    @GetMapping("/api/news")
    public List<InningsRecord> news() { return content.recentInnings(CricketSimulatorService.MATCH_ID, 6); }

    @PostMapping("/api/matches/{id}/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    public Prediction predict(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                              @Valid @RequestBody Requests.PredictionRequest body) {
        return predictions.submit(id, user, body);
    }

    @GetMapping("/api/matches/{id}/leaderboard")
    public List<LeaderboardCalculator.Entry> leaderboard(@PathVariable String id) { return predictions.leaderboard(id); }

    @GetMapping("/api/matches/{id}/chat")
    public List<Responses.ChatView> history(@PathVariable String id, @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "50") int size) {
        return chat.history(id, page, size);
    }

    @PostMapping("/api/matches/{id}/chat")
    @ResponseStatus(HttpStatus.CREATED)
    public Responses.ChatView post(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                                   @Valid @RequestBody Requests.Chat body) {
        return chat.post(id, user, body.text());
    }

    @PostMapping("/api/matches/{id}/ask")
    public Responses.Answer ask(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                                @Valid @RequestBody Requests.Ask body) {
        return new Responses.Answer(ask.ask(id, user, body.question()));
    }

    /** ADMIN only, enforced in SecurityConfig. */
    @PostMapping("/api/matches/{id}/simulate")
    public Ball simulate(@PathVariable String id) {
        if (!CricketSimulatorService.MATCH_ID.equals(matches.require(id).id())) {
            throw new com.krikbuzz.exception.ApiException(HttpStatus.BAD_REQUEST, "Only the demo match can be simulated");
        }
        return simulator.simulateOne();
    }
}
