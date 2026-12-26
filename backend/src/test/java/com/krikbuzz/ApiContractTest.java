package com.krikbuzz;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Runs against a real MongoDB. Set MONGODB_TEST_URI to a throwaway database. */
@EnabledIfEnvironmentVariable(named = "MONGODB_TEST_URI", matches = ".+")
@SpringBootTest(properties = {
        "spring.data.mongodb.uri=${MONGODB_TEST_URI}",
        "krikbuzz.jwt.secret=test-only-secret-test-only-secret-32",
        "krikbuzz.gemini.api-key=",
        "krikbuzz.simulator.enabled=false",
        "krikbuzz.admin.email=admin@test.local",
        "krikbuzz.admin.password=test-only-admin-password"})
@AutoConfigureMockMvc
class ApiContractTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String token(String path, Map<String, String> body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(response).get("token").asText();
    }

    @Test void requiredEndpoints() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
        mvc.perform(get("/api/matches")).andExpect(status().isOk());
        mvc.perform(get("/api/matches/demo/balls?since=0")).andExpect(jsonPath("$.balls").isArray());
        mvc.perform(get("/api/matches/demo/leaderboard")).andExpect(status().isOk());
        mvc.perform(post("/api/matches/demo/chat").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isUnauthorized());

        String fan = token("/api/auth/signup", Map.of("name", "Test User",
                "email", UUID.randomUUID() + "@example.com", "password", "password123", "role", "ADMIN"));
        mvc.perform(post("/api/matches/demo/simulate").header("Authorization", fan)).andExpect(status().isForbidden());

        String admin = token("/api/auth/login",
                Map.of("email", "admin@test.local", "password", "test-only-admin-password"));
        mvc.perform(post("/api/matches/demo/simulate").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.seq").isNumber());

        String scoreboard = mvc.perform(get("/api/matches/demo")).andReturn().getResponse().getContentAsString();
        var match = json.readTree(scoreboard);
        String prediction = json.writeValueAsString(Map.of("innings", match.at("/match/currentInnings").asInt(),
                "over", match.get("openOver").asInt(), "bucket", "6-10"));
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", fan)
                .contentType(MediaType.APPLICATION_JSON).content(prediction)).andExpect(status().isCreated());
        mvc.perform(post("/api/matches/demo/predictions").header("Authorization", fan)
                .contentType(MediaType.APPLICATION_JSON).content(prediction)).andExpect(status().isConflict());
        mvc.perform(post("/api/matches/demo/chat").header("Authorization", fan)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Great shot!\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/matches/demo/chat").header("Authorization", fan)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"you idiot\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/matches/demo/ask").header("Authorization", fan)
                .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"Who will win?\"}"))
                .andExpect(jsonPath("$.answer").value("The match data does not contain the answer to that question."));
    }
}
