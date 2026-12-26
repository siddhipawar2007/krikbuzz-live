package com.krikbuzz.simulator;

import com.krikbuzz.ai.InningsSummarizer;
import com.krikbuzz.config.AppProperties;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.Ball;
import com.krikbuzz.model.InningsRecord;
import com.krikbuzz.model.Match;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.ContentRepository;
import com.krikbuzz.repository.LeaseRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.CommentaryService;
import com.krikbuzz.service.MatchBroadcaster;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.util.Overs;
import com.krikbuzz.util.Scorecard;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Bowls the demo match. Stored balls are the source of truth; the match document is a
 * projection that is rewritten after every ball.
 */
@Service
@Order(3)
public class CricketSimulatorService implements ApplicationRunner {
    public static final String MATCH_ID = "demo";
    private static final Logger log = LoggerFactory.getLogger(CricketSimulatorService.class);
    private static final long LEASE_MILLIS = 10_000;

    private final MatchRepository matches;
    private final BallRepository balls;
    private final ContentRepository content;
    private final LeaseRepository lease;
    private final PredictionService predictions;
    private final CommentaryService commentary;
    private final MatchService matchService;
    private final MatchBroadcaster broadcaster;
    private final OutcomeGenerator generator;
    private final AppProperties.Simulator config;
    private final Clock clock;
    private volatile boolean running;
    private volatile boolean ready;

    public CricketSimulatorService(MatchRepository matches, BallRepository balls, ContentRepository content,
                                   LeaseRepository lease, PredictionService predictions, CommentaryService commentary,
                                   MatchService matchService, MatchBroadcaster broadcaster,
                                   OutcomeGenerator generator, AppProperties props, Clock clock) {
        this.matches = matches;
        this.balls = balls;
        this.content = content;
        this.lease = lease;
        this.predictions = predictions;
        this.commentary = commentary;
        this.matchService = matchService;
        this.broadcaster = broadcaster;
        this.generator = generator;
        this.config = props.simulator();
        this.clock = clock;
        this.running = config.enabled();
    }

    @Override public void run(ApplicationArguments args) {
        if (matches.findById(MATCH_ID).isEmpty()) matches.save(newMatch(1, clock.instant()));
        seedUpcoming("fixture-1", "Pune Panthers", "Mumbai Mariners");
        seedUpcoming("fixture-2", "Nashik Warriors", "Aurangabad Aces");
        ready = true;
    }

    public void start() { running = true; }

    public void stop() { running = false; }

    public boolean isRunning() { return running; }

    @Scheduled(fixedRateString = "${krikbuzz.simulator.interval-ms}")
    public void tick() {
        if (!ready || !running) return;
        try {
            if (lease.acquire("simulator-" + MATCH_ID, LEASE_MILLIS)) bowl();
        } catch (RuntimeException e) {
            log.error("Simulator tick failed; retrying on the next one", e);
        }
    }

    /** Manual trigger for admins. */
    public Ball simulateOne() {
        if (!lease.acquire("simulator-" + MATCH_ID, LEASE_MILLIS)) {
            throw new ApiException(HttpStatus.CONFLICT, "Another server instance is running the simulator");
        }
        Ball ball = bowl();
        if (ball == null) ball = bowl();   // the first call only closed an innings
        return ball;
    }

    private synchronized Ball bowl() {
        Match m = matches.findById(MATCH_ID).orElseThrow();
        if ("COMPLETED".equals(m.status())) {
            m = matches.save(newMatch(m.cycle() + 1, m.createdAt(), m.lockedThrough()));
        }
        int innings = m.currentInnings();
        Team bat = MatchService.batting(innings);
        Team bowl = MatchService.bowling(innings);
        List<Ball> played = new ArrayList<>(balls.innings(MATCH_ID, m.cycle(), innings));
        ScoringEngine.State state = ScoringEngine.replay(played, bat, bowl);
        if (ScoringEngine.inningsOver(state, config.oversPerInnings(), m.target())) {
            finishInnings(m, played);   // also recovers from a crash after the last ball
            return null;
        }

        Ball next = ScoringEngine.deliver(state, generator.next(), MATCH_ID, m.cycle(), innings,
                balls.latestSeq(MATCH_ID) + 1, clock.instant());
        matches.lockThrough(MATCH_ID, Match.overKey(m.cycle(), innings, next.over()));
        Ball saved;
        try {
            saved = balls.insert(next);
        } catch (DuplicateKeyException alreadyBowled) {
            return null;
        }
        played.add(saved);
        state = ScoringEngine.apply(state, saved, bat, bowl);
        matches.save(project(m, state, saved.over()));

        broadcaster.ball(saved);
        commentary.generate(saved);
        boolean over = ScoringEngine.inningsOver(state, config.oversPerInnings(), m.target());
        if (predictions.settle(MATCH_ID, m.cycle(), innings, played, over)) {
            broadcaster.event(MATCH_ID, "leaderboard", Map.of("over", saved.over()));
        }
        if (over) finishInnings(matches.findById(MATCH_ID).orElseThrow(), played);
        broadcaster.event(MATCH_ID, "scoreboard", matchService.scoreboard(MATCH_ID));
        return saved;
    }

    private void finishInnings(Match m, List<Ball> played) {
        int innings = m.currentInnings();
        Scorecard card = Scorecard.from(played);
        InningsRecord record = InningsSummarizer.summarise(MATCH_ID, m.cycle(), innings,
                MatchService.batting(innings).name(), card, clock.instant());
        content.saveInnings(record);
        commentary.summarise(record);
        predictions.settle(MATCH_ID, m.cycle(), innings, played, true);
        if (innings == 1) {
            matches.save(new Match(m.id(), m.teamA(), m.teamB(), "LIVE", m.cycle(), 2, 0, 0, 0, "0.0", 0,
                    m.lockedThrough(), card.runs() + 1, null, m.createdAt()));
        } else {
            int target = m.target();
            String result = card.runs() >= target
                    ? MatchService.batting(2).name() + " won by " + (10 - card.wickets()) + " wickets"
                    : card.runs() == target - 1 ? "Match tied"
                    : MatchService.batting(1).name() + " won by " + (target - 1 - card.runs()) + " runs";
            matches.save(new Match(m.id(), m.teamA(), m.teamB(), "COMPLETED", m.cycle(), 2, card.runs(),
                    card.wickets(), card.legalBalls(), card.overs(), card.runRate(), m.lockedThrough(), target,
                    result, m.createdAt()));
        }
    }

    private Match project(Match m, ScoringEngine.State s, int over) {
        return new Match(m.id(), m.teamA(), m.teamB(), "LIVE", m.cycle(), m.currentInnings(), s.runs(), s.wickets(),
                s.legalBalls(), Overs.format(s.legalBalls()), Overs.perOver(s.runs(), s.legalBalls()),
                Math.max(m.lockedThrough(), Match.overKey(m.cycle(), m.currentInnings(), over)),
                m.target(), null, m.createdAt());
    }

    private Match newMatch(int cycle, Instant createdAt) { return newMatch(cycle, createdAt, 0); }

    private Match newMatch(int cycle, Instant createdAt, long lockedThrough) {
        return new Match(MATCH_ID, Team.NAGPUR.name(), Team.NASHIK.name(), "LIVE", cycle, 1, 0, 0, 0, "0.0", 0,
                lockedThrough, null, null, createdAt);
    }

    private void seedUpcoming(String id, String a, String b) {
        if (matches.findById(id).isEmpty()) {
            matches.save(new Match(id, a, b, "UPCOMING", 0, 1, 0, 0, 0, "0.0", 0, 0, null, null, clock.instant()));
        }
    }
}
