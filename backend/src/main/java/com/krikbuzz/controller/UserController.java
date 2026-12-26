package com.krikbuzz.controller;

import com.krikbuzz.dto.Responses;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.Prediction;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.simulator.CricketSimulatorService;
import com.krikbuzz.util.LeaderboardCalculator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    public record Profile(Responses.UserView user, LeaderboardCalculator.Entry stats, List<Prediction> history) { }

    private final UserRepository users;
    private final PredictionService predictions;

    public UserController(UserRepository users, PredictionService predictions) {
        this.users = users;
        this.predictions = predictions;
    }

    @GetMapping("/api/me")
    public Profile me(@AuthenticationPrincipal AuthUser principal) {
        var user = users.findById(principal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
        var stats = predictions.leaderboard(CricketSimulatorService.MATCH_ID).stream()
                .filter(e -> e.userId().equals(user.id())).findFirst().orElse(null);
        return new Profile(Responses.UserView.of(user), stats, predictions.history(user.id()));
    }
}
