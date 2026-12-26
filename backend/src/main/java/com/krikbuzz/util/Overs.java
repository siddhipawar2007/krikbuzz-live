package com.krikbuzz.util;

public final class Overs {
    private Overs() { }

    /** 27 legal balls is "4.3". */
    public static String format(int legalBalls) { return legalBalls / 6 + "." + legalBalls % 6; }

    public static double perOver(int runs, int legalBalls) {
        return legalBalls == 0 ? 0 : Math.round(runs * 600.0 / legalBalls) / 100.0;
    }
}
