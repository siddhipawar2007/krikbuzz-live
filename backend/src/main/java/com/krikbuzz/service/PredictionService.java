package com.krikbuzz.service;

import com.krikbuzz.config.AppProperties;
import com.krikbuzz.dto.Requests;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.Ball;
import com.krikbuzz.model.Bucket;
import com.krikbuzz.model.Match;
import com.krikbuzz.model.Prediction;
import com.krikbuzz.model.PredictionResult;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.util.LeaderboardCalculator;
import java.time.Clock;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PredictionService {
    private final PredictionRepository predictions;
    private final MatchService matches;
    private final AppProperties props;
    private final Clock clock;

    public PredictionService(PredictionRepository predictions, MatchService matches, AppProperties props, Clock clock) {
        this.predictions = predictions;
        this.matches = matches;
        this.props = props;
        this.clock = clock;
    }

    public Prediction submit(String matchId, AuthUser user, Requests.PredictionRequest request) {
        Bucket bucket = Bucket.fromLabel(request.bucket()).orElseThrow(
                () -> new ApiException(HttpStatus.BAD_REQUEST, "bucket must be 0-5, 6-10 or 11+"));
        Match m = matches.require(matchId);
        if (!"LIVE".equals(m.status())) throw conflict("This match is not live");
        if (request.innings() != m.currentInnings()) throw conflict("That innings is not in progress");
        int started = MatchService.startedOvers(m);
        if (request.over() <= started) throw conflict("Predictions for that over are locked");
        if (request.over() != started + 1 || request.over() > props.simulator().oversPerInnings()) {
            throw conflict("Only the next over can be predicted");
        }
        Prediction saved;
        try {
            saved = predictions.insert(new Prediction(null, matchId, user.id(), user.name(), m.cycle(),
                    request.innings(), request.over(), bucket.label(), 0, "PENDING", clock.instant()));
        } catch (DuplicateKeyException e) {
            throw conflict("You already predicted this over");
        }
        // The simulator locks the over before saving its first ball. Checking again after the insert
        // closes the gap between the first check and the write, even across instances.
        Match now = matches.require(matchId);
        if (now.lockedThrough() >= Match.overKey(m.cycle(), request.innings(), request.over())) {
            predictions.delete(saved.id());
            throw conflict("Predictions for that over are locked");
        }
        return saved;
    }

    /** Scores every pending prediction whose over has finished. Safe to call repeatedly. */
    public boolean settle(String matchId, int cycle, int innings, List<Ball> inningsBalls, boolean inningsOver) {
        boolean changed = false;
        for (Prediction p : predictions.pending(matchId)) {
            if (p.cycle() != cycle || p.innings() != innings) continue;
            List<Ball> over = inningsBalls.stream().filter(b -> b.over() == p.over()).toList();
            boolean complete = over.stream().filter(Ball::legalDelivery).count() == 6;
            if (!complete && !inningsOver) continue;
            if (over.isEmpty()) {   // the innings ended before this over began
                predictions.settle(result(p, -1, 0, false), "VOID");
            } else {
                int runs = over.stream().mapToInt(Ball::totalRuns).sum();
                int points = Bucket.fromLabel(p.bucket()).orElseThrow().pointsAgainst(Bucket.forRuns(runs));
                predictions.settle(result(p, runs, points, points == 10), "SCORED");
            }
            changed = true;
        }
        return changed;
    }

    public List<LeaderboardCalculator.Entry> leaderboard(String matchId) {
        matches.require(matchId);
        return LeaderboardCalculator.rank(predictions.results(matchId));
    }

    public List<Prediction> history(String userId) { return predictions.byUser(userId, 100); }

    public long count(String matchId) { return predictions.count(matchId); }

    private PredictionResult result(Prediction p, int runs, int points, boolean correct) {
        return new PredictionResult(null, p.id(), p.matchId(), p.userId(), p.username(), p.cycle(), p.innings(),
                p.over(), runs, p.bucket(), points, correct, clock.instant());
    }

    private static ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT, message); }
}
