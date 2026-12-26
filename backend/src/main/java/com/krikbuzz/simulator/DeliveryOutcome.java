package com.krikbuzz.simulator;

import com.krikbuzz.model.ExtraType;

public record DeliveryOutcome(int batRuns, int extras, ExtraType type, boolean wicket, String dismissal) {

    public DeliveryOutcome {
        if (batRuns < 0 || extras < 0) throw new IllegalArgumentException("runs cannot be negative");
        if (type == ExtraType.NONE && extras != 0) throw new IllegalArgumentException("extras need a type");
        if (type != ExtraType.NONE && type != ExtraType.NO_BALL && batRuns != 0)
            throw new IllegalArgumentException("bat runs are not possible on " + type);
        if (wicket && (!type.isLegal() || batRuns != 0 || extras != 0))
            throw new IllegalArgumentException("simulated wickets fall on legal, scoreless deliveries");
    }

    public static DeliveryOutcome runs(int r) { return new DeliveryOutcome(r, 0, ExtraType.NONE, false, null); }
    public static DeliveryOutcome wicket(String how) { return new DeliveryOutcome(0, 0, ExtraType.NONE, true, how); }
    public static DeliveryOutcome wide() { return new DeliveryOutcome(0, 1, ExtraType.WIDE, false, null); }
    public static DeliveryOutcome noBall(int batRuns) { return new DeliveryOutcome(batRuns, 1, ExtraType.NO_BALL, false, null); }
    public static DeliveryOutcome bye(int r) { return new DeliveryOutcome(0, r, ExtraType.BYE, false, null); }
    public static DeliveryOutcome legBye(int r) { return new DeliveryOutcome(0, r, ExtraType.LEG_BYE, false, null); }
}
