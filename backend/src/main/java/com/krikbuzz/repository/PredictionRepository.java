package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import com.krikbuzz.model.Prediction;
import com.krikbuzz.model.PredictionResult;
import java.util.List;

@Repository
public class PredictionRepository {
    private final MongoTemplate mongo;

    public PredictionRepository(MongoTemplate mongo) { this.mongo = mongo; }

    /** Fails with DuplicateKeyException for a second prediction on the same over. */
    public Prediction insert(Prediction p) { return mongo.insert(p, "predictions"); }

    public void delete(String id) { mongo.remove(Query.query(where("_id").is(id)), Prediction.class, "predictions"); }

    public List<Prediction> pending(String matchId) {
        return mongo.find(Query.query(where("matchId").is(matchId).and("status").is("PENDING")),
                Prediction.class, "predictions");
    }

    public List<Prediction> byUser(String userId, int limit) {
        Query q = Query.query(where("userId").is(userId)).with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(limit);
        return mongo.find(q, Prediction.class, "predictions");
    }

    /** Idempotent: the result is keyed by prediction id, and only a PENDING prediction changes. */
    public void settle(PredictionResult r, String status) {
        if (r.actualRuns() >= 0) {
            mongo.upsert(Query.query(where("predictionId").is(r.predictionId())), new Update()
                    .setOnInsert("matchId", r.matchId()).setOnInsert("userId", r.userId())
                    .setOnInsert("username", r.username()).setOnInsert("cycle", r.cycle())
                    .setOnInsert("innings", r.innings()).setOnInsert("over", r.over())
                    .setOnInsert("actualRuns", r.actualRuns()).setOnInsert("bucket", r.bucket())
                    .setOnInsert("points", r.points()).setOnInsert("correct", r.correct())
                    .setOnInsert("createdAt", r.createdAt()), "prediction_results");
        }
        mongo.updateFirst(Query.query(where("_id").is(r.predictionId()).and("status").is("PENDING")),
                Update.update("status", status).set("points", r.points()), Prediction.class, "predictions");
    }

    public List<PredictionResult> results(String matchId) {
        return mongo.find(Query.query(where("matchId").is(matchId)), PredictionResult.class, "prediction_results");
    }

    public long count(String matchId) {
        return mongo.count(Query.query(where("matchId").is(matchId)), "predictions");
    }
}
