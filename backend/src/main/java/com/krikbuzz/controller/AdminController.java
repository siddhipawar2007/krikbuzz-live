package com.krikbuzz.controller;

import com.krikbuzz.ai.GeminiClient;
import com.krikbuzz.service.ChatService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.simulator.CricketSimulatorService;
import com.krikbuzz.websocket.BallHub;
import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every path here requires the ADMIN role (SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final CricketSimulatorService simulator;
    private final MatchService matches;
    private final PredictionService predictions;
    private final ChatService chat;
    private final BallHub hub;
    private final MongoTemplate mongo;
    private final GeminiClient gemini;

    public AdminController(CricketSimulatorService simulator, MatchService matches, PredictionService predictions,
                           ChatService chat, BallHub hub, MongoTemplate mongo, GeminiClient gemini) {
        this.simulator = simulator;
        this.matches = matches;
        this.predictions = predictions;
        this.chat = chat;
        this.hub = hub;
        this.mongo = mongo;
        this.gemini = gemini;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        String id = CricketSimulatorService.MATCH_ID;
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("match", matches.require(id));
        s.put("simulatorRunning", simulator.isRunning());
        s.put("connectedFans", hub.connected());
        s.put("recentBalls", matches.recentBalls(id, 10));
        s.put("recentChat", chat.history(id, 0, 10));
        s.put("predictions", predictions.count(id));
        s.put("database", ping());
        s.put("geminiConfigured", gemini.configured());
        s.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        return s;
    }

    @PostMapping("/simulator/start")
    public Map<String, Boolean> start() {
        simulator.start();
        return Map.of("running", true);
    }

    @PostMapping("/simulator/stop")
    public Map<String, Boolean> stop() {
        simulator.stop();
        return Map.of("running", false);
    }

    private String ping() {
        try {
            mongo.executeCommand(new Document("ping", 1));
            return "up";
        } catch (RuntimeException e) {
            return "down";
        }
    }
}
