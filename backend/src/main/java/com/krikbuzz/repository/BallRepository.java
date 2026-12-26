package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import com.krikbuzz.model.Ball;
import com.krikbuzz.websocket.BallStore;
import java.util.List;

@Repository
public class BallRepository implements BallStore {
    private final MongoTemplate mongo;

    public BallRepository(MongoTemplate mongo) { this.mongo = mongo; }

    public Ball insert(Ball ball) { return mongo.insert(ball, "balls"); }

    @Override public List<Ball> after(String matchId, long since, int limit) {
        Query q = Query.query(where("matchId").is(matchId).and("seq").gt(since)).with(Sort.by("seq")).limit(limit);
        return mongo.find(q, Ball.class, "balls");
    }

    @Override public long latestSeq(String matchId) {
        Query q = Query.query(where("matchId").is(matchId)).with(Sort.by(Sort.Direction.DESC, "seq")).limit(1);
        Ball last = mongo.findOne(q, Ball.class, "balls");
        return last == null ? 0 : last.seq();
    }

    public List<Ball> innings(String matchId, int cycle, int innings) {
        Query q = Query.query(where("matchId").is(matchId).and("cycle").is(cycle).and("innings").is(innings))
                .with(Sort.by("seq"));
        return mongo.find(q, Ball.class, "balls");
    }

    public void setCommentary(String matchId, long seq, String text) {
        mongo.updateFirst(Query.query(where("matchId").is(matchId).and("seq").is(seq)),
                Update.update("commentary", text), "balls");
    }
}
