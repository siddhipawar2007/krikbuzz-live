package com.krikbuzz.util;

import com.krikbuzz.model.PredictionResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LeaderboardCalculator {

    public record Entry(int rank, String userId, String username, int points, int correct, int total, double accuracy) { }

    private LeaderboardCalculator() { }

    /** Ordered by points, then correct picks, then name. Equal points and correct picks share a rank. */
    public static List<Entry> rank(List<PredictionResult> results) {
        Map<String, List<PredictionResult>> byUser = new LinkedHashMap<>();
        results.forEach(r -> byUser.computeIfAbsent(r.userId(), k -> new ArrayList<>()).add(r));

        List<Entry> unranked = new ArrayList<>();
        byUser.forEach((userId, rs) -> {
            int points = rs.stream().mapToInt(PredictionResult::points).sum();
            int correct = (int) rs.stream().filter(PredictionResult::correct).count();
            unranked.add(new Entry(0, userId, rs.get(0).username(), points, correct, rs.size(),
                    Math.round(correct * 1000.0 / rs.size()) / 10.0));
        });
        unranked.sort(Comparator.comparingInt(Entry::points).reversed()
                .thenComparing(Comparator.comparingInt(Entry::correct).reversed())
                .thenComparing(Entry::username));

        List<Entry> ranked = new ArrayList<>();
        for (int i = 0; i < unranked.size(); i++) {
            Entry e = unranked.get(i);
            Entry prev = i == 0 ? null : ranked.get(i - 1);
            int rank = prev != null && prev.points() == e.points() && prev.correct() == e.correct() ? prev.rank() : i + 1;
            ranked.add(new Entry(rank, e.userId(), e.username(), e.points(), e.correct(), e.total(), e.accuracy()));
        }
        return ranked;
    }
}
