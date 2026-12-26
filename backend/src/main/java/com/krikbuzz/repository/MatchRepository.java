package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import com.krikbuzz.model.Match;
import java.util.List;
import java.util.Optional;

@Repository
public class MatchRepository {
    private final MongoTemplate mongo;

    public MatchRepository(MongoTemplate mongo) { this.mongo = mongo; }

    public Optional<Match> findById(String id) {
        return Optional.ofNullable(mongo.findById(id, Match.class, "matches"));
    }

    public List<Match> findAll() {
        return mongo.find(new Query().with(Sort.by("createdAt")).limit(50), Match.class, "matches");
    }

    public Match save(Match match) { return mongo.save(match, "matches"); }

    /** Atomic and monotonic: predictions for this over are closed from now on. */
    public void lockThrough(String id, long overKey) {
        mongo.updateFirst(Query.query(where("_id").is(id)), new Update().max("lockedThrough", overKey), "matches");
    }
}
