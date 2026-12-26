package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;

/** A time-limited lock in MongoDB so that only one application instance runs the simulator. */
@Repository
public class LeaseRepository {
    private final MongoTemplate mongo;
    private final String owner = UUID.randomUUID().toString();

    public LeaseRepository(MongoTemplate mongo) { this.mongo = mongo; }

    public boolean acquire(String name, long millis) {
        Instant now = Instant.now();
        Query q = Query.query(where("_id").is(name)
                .orOperator(where("owner").is(owner), where("expiresAt").lt(now)));
        try {
            mongo.upsert(q, Update.update("owner", owner).set("expiresAt", now.plusMillis(millis)), "locks");
            return true;
        } catch (DuplicateKeyException heldElsewhere) {
            return false;
        }
    }
}
