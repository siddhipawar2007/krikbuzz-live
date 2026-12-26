package com.krikbuzz.repository;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import com.krikbuzz.model.ChatMessage;
import com.krikbuzz.model.Commentary;
import com.krikbuzz.model.InningsRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Chat, commentary and innings summaries. */
@Repository
public class ContentRepository {
    private final MongoTemplate mongo;

    public ContentRepository(MongoTemplate mongo) { this.mongo = mongo; }

    public ChatMessage saveChat(ChatMessage m) { return mongo.insert(m, "chat_messages"); }

    /** Newest page, returned oldest first. */
    public List<ChatMessage> chat(String matchId, int page, int size) {
        Query q = Query.query(where("matchId").is(matchId)).with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .skip((long) page * size).limit(size);
        List<ChatMessage> list = new ArrayList<>(mongo.find(q, ChatMessage.class, "chat_messages"));
        Collections.reverse(list);
        return list;
    }

    public void saveCommentary(Commentary c) {
        mongo.upsert(Query.query(where("matchId").is(c.matchId()).and("seq").is(c.seq())),
                Update.update("text", c.text()).set("source", c.source()).set("createdAt", c.createdAt()), "commentary");
    }

    public void saveInnings(InningsRecord r) {
        mongo.upsert(Query.query(where("matchId").is(r.matchId()).and("cycle").is(r.cycle()).and("number").is(r.number())),
                new Update().set("battingTeam", r.battingTeam()).set("runs", r.runs()).set("wickets", r.wickets())
                        .set("legalBalls", r.legalBalls()).set("topScorer", r.topScorer())
                        .set("bestBowling", r.bestBowling()).set("highlights", r.highlights())
                        .setOnInsert("summary", r.summary()).setOnInsert("createdAt", r.createdAt()), "innings");
    }

    public void setSummary(String matchId, int cycle, int number, String summary) {
        mongo.updateFirst(Query.query(where("matchId").is(matchId).and("cycle").is(cycle).and("number").is(number)),
                Update.update("summary", summary), "innings");
    }

    public List<InningsRecord> recentInnings(String matchId, int limit) {
        Query q = Query.query(where("matchId").is(matchId)).with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(limit);
        return mongo.find(q, InningsRecord.class, "innings");
    }
}
