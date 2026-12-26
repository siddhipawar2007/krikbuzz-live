package com.krikbuzz.simulator;

import java.util.random.RandomGenerator;

/** Weighted T20-like outcomes (weights add up to 100). */
public final class OutcomeGenerator {

    private static final String[] DISMISSALS = {"bowled", "caught", "lbw"};
    private final RandomGenerator random;

    public OutcomeGenerator(RandomGenerator random) { this.random = random; }

    public DeliveryOutcome next() {
        int p = random.nextInt(100);
        if (p < 33) return DeliveryOutcome.runs(0);
        if (p < 61) return DeliveryOutcome.runs(1);
        if (p < 69) return DeliveryOutcome.runs(2);
        if (p < 70) return DeliveryOutcome.runs(3);
        if (p < 81) return DeliveryOutcome.runs(4);
        if (p < 86) return DeliveryOutcome.runs(6);
        if (p < 91) return DeliveryOutcome.wicket(DISMISSALS[random.nextInt(DISMISSALS.length)]);
        if (p < 95) return DeliveryOutcome.wide();
        if (p < 97) return DeliveryOutcome.noBall(random.nextBoolean() ? 1 : 0);
        if (p < 98) return DeliveryOutcome.bye(1);
        return DeliveryOutcome.legBye(1);
    }
}
