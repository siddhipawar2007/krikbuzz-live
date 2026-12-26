package com.krikbuzz.ai;

import com.krikbuzz.model.Ball;

/** Rule-based commentary. Its text is also the fact sheet Gemini is allowed to rephrase. */
public final class CommentaryFallback {
    private CommentaryFallback() { }

    public static String line(Ball b) {
        String who = b.bowler() + " to " + b.batsman() + ": ";
        if (b.wicket()) return who + "OUT, " + b.dismissal() + "! " + b.batsman() + " has to go.";
        return who + switch (b.extrasType()) {
            case WIDE -> "wide ball, " + plural(b.extras()) + " added.";
            case NO_BALL -> "no-ball, " + plural(b.totalRuns()) + " in total.";
            case BYE -> plural(b.extras()) + " taken as byes.";
            case LEG_BYE -> plural(b.extras()) + " taken as leg byes.";
            case NONE -> switch (b.runs()) {
                case 0 -> "no run.";
                case 4 -> "FOUR! Finds the boundary.";
                case 6 -> "SIX! All the way over the rope.";
                default -> plural(b.runs()) + " taken.";
            };
        };
    }

    private static String plural(int n) { return n + (n == 1 ? " run" : " runs"); }
}
