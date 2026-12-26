package com.krikbuzz.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.model.Ball;
import com.krikbuzz.websocket.BallHub;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Builds the JSON sent over the WebSocket. */
@Component
public class MatchBroadcaster {
    private final BallHub hub;
    private final ObjectMapper json;

    public MatchBroadcaster(BallHub hub, ObjectMapper json) {
        this.hub = hub;
        this.json = json;
    }

    /** "runs" is the total added by the delivery. */
    public String encode(Ball b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "ball");
        m.put("seq", b.seq());
        m.put("matchId", b.matchId());
        m.put("innings", b.innings());
        m.put("over", b.over());
        m.put("ball", b.ball());
        m.put("runs", b.totalRuns());
        m.put("wicket", b.wicket());
        m.put("score", b.score());
        m.put("wickets", b.wickets());
        m.put("batRuns", b.runs());
        m.put("extras", b.extras());
        m.put("extrasType", b.extrasType());
        m.put("batsman", b.batsman());
        m.put("bowler", b.bowler());
        m.put("commentary", b.commentary());
        m.put("cycle", b.cycle());
        m.put("createdAt", b.createdAt().toString());
        return write(m);
    }

    public void ball(Ball b) { hub.publish(b); }

    public void event(String matchId, String type, Object data) {
        hub.broadcast(matchId, write(Map.of("type", type, "data", data)));
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
