package com.krikbuzz.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

@Configuration
public class MongoConfig {

    @Bean @Order(1) ApplicationRunner indexes(MongoTemplate mongo) {
        return args -> {
            mongo.indexOps("users").ensureIndex(new Index().on("email", Direction.ASC).unique());
            mongo.indexOps("balls").ensureIndex(new Index().on("matchId", Direction.ASC).on("seq", Direction.ASC).unique());
            mongo.indexOps("balls").ensureIndex(new Index().on("matchId", Direction.ASC).on("cycle", Direction.ASC)
                    .on("innings", Direction.ASC).on("seq", Direction.ASC));
            // cycle is part of the key because the demo match restarts with the same innings and over numbers
            mongo.indexOps("predictions").ensureIndex(new Index().on("matchId", Direction.ASC).on("userId", Direction.ASC)
                    .on("cycle", Direction.ASC).on("innings", Direction.ASC).on("over", Direction.ASC).unique());
            mongo.indexOps("predictions").ensureIndex(new Index().on("matchId", Direction.ASC).on("status", Direction.ASC));
            mongo.indexOps("prediction_results").ensureIndex(new Index().on("predictionId", Direction.ASC).unique());
            mongo.indexOps("prediction_results").ensureIndex(new Index().on("matchId", Direction.ASC));
            mongo.indexOps("chat_messages").ensureIndex(new Index().on("matchId", Direction.ASC).on("createdAt", Direction.DESC));
            mongo.indexOps("commentary").ensureIndex(new Index().on("matchId", Direction.ASC).on("seq", Direction.ASC).unique());
            mongo.indexOps("innings").ensureIndex(new Index().on("matchId", Direction.ASC).on("cycle", Direction.ASC)
                    .on("number", Direction.ASC).unique());
        };
    }
}
