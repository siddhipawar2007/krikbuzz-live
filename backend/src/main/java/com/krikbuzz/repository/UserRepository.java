package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import com.krikbuzz.model.User;
import java.util.Optional;

@Repository
public class UserRepository {
    private final MongoTemplate mongo;

    public UserRepository(MongoTemplate mongo) { this.mongo = mongo; }

    /** Fails with DuplicateKeyException when the email is taken. */
    public User insert(User user) { return mongo.insert(user, "users"); }

    public Optional<User> findByEmail(String email) {
        return Optional.ofNullable(mongo.findOne(Query.query(where("email").is(email)), User.class, "users"));
    }

    public Optional<User> findById(String id) {
        return Optional.ofNullable(mongo.findById(id, User.class, "users"));
    }
}
