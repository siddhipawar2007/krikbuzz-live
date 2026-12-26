package com.krikbuzz.model;

import java.util.Arrays;
import java.util.Optional;

public enum Bucket {
    LOW("0-5"), MEDIUM("6-10"), HIGH("11+");

    private final String label;

    Bucket(String label) { this.label = label; }

    public String label() { return label; }

    public static Optional<Bucket> fromLabel(String label) {
        return Arrays.stream(values()).filter(b -> b.label.equals(label)).findFirst();
    }

    public static Bucket forRuns(int runs) {
        return runs <= 5 ? LOW : runs <= 10 ? MEDIUM : HIGH;
    }

    /** 10 for the right bucket, 3 for a neighbouring one, otherwise 0. */
    public int pointsAgainst(Bucket actual) {
        int distance = Math.abs(ordinal() - actual.ordinal());
        return distance == 0 ? 10 : distance == 1 ? 3 : 0;
    }
}
