package com.krikbuzz.service;

import com.krikbuzz.ai.MatchFacts;
import com.krikbuzz.config.AppProperties;
import com.krikbuzz.dto.Responses;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.Ball;
import com.krikbuzz.model.Match;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.simulator.ScoringEngine;
import com.krikbuzz.simulator.Team;
import com.krikbuzz.util.Scorecard;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MatchService {
    private final MatchRepository matches;
    private final BallRepository balls;
    private final AppProperties props;

    public MatchService(MatchRepository matches, BallRepository balls, AppProperties props) {
        this.matches = matches;
        this.balls = balls;
        this.props = props;
    }

    public static Team batting(int innings) { return innings == 1 ? Team.NAGPUR : Team.NASHIK; }

    public static Team bowling(int innings) { return innings == 1 ? Team.NASHIK : Team.NAGPUR; }

    /** The highest over of this innings that has started, or 0. */
    public static int startedOvers(Match m) {
        long base = Match.overKey(m.cycle(), m.currentInnings(), 0);
        long over = m.lockedThrough() - base;
        return over > 0 && over < 100 ? (int) over : 0;
    }

    public Match require(String id) {
        return matches.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
    }

    public List<Match> all() { return matches.findAll(); }

    public List<Ball> ballsSince(String id, long since, int limit) {
        require(id);
        return balls.after(id, Math.max(0, since), Math.min(Math.max(limit, 1), 5000));
    }

    public List<Ball> recentBalls(String id, int count) {
        return balls.after(id, Math.max(0, balls.latestSeq(id) - count), count);
    }

    public Responses.Scoreboard scoreboard(String id) {
        Match m = require(id);
        if ("UPCOMING".equals(m.status())) {
            return new Responses.Scoreboard(m, m.teamA(), m.teamB(), Scorecard.from(List.of()), null,
                    null, null, null, List.of(), 0, props.simulator().oversPerInnings());
        }
        Team bat = batting(m.currentInnings());
        Team bowl = bowling(m.currentInnings());
        List<Ball> innings = balls.innings(id, m.cycle(), m.currentInnings());
        ScoringEngine.State state = ScoringEngine.replay(innings, bat, bowl);
        Scorecard previous = m.currentInnings() == 2 ? Scorecard.from(balls.innings(id, m.cycle(), 1)) : null;
        int open = "LIVE".equals(m.status()) && startedOvers(m) < props.simulator().oversPerInnings()
                ? startedOvers(m) + 1 : 0;
        return new Responses.Scoreboard(m, bat.name(), bowl.name(), Scorecard.from(innings), previous,
                state.striker(), state.nonStriker(), state.bowler(),
                innings.subList(Math.max(0, innings.size() - 6), innings.size()), open,
                props.simulator().oversPerInnings());
    }

    public MatchFacts facts(String id) {
        Responses.Scoreboard s = scoreboard(id);
        List<Ball> innings = balls.innings(id, s.match().cycle(), s.match().currentInnings());
        int completed = s.current().legalBalls() / 6;
        int runs = innings.stream().filter(b -> b.over() == completed).mapToInt(Ball::totalRuns).sum();
        return new MatchFacts(s.battingTeam(), s.bowlingTeam(), s.current(),
                s.previous() == null ? null : s.bowlingTeam(), s.previous(), s.striker(), s.nonStriker(),
                s.bowler(), s.match().target(), completed == 0 ? null : completed, runs);
    }
}
