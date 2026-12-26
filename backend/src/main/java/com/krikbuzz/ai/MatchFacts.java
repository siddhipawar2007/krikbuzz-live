package com.krikbuzz.ai;

import com.krikbuzz.util.Scorecard;

/** Verified data for one match, computed in Java from stored balls. {@code previous} may be null. */
public record MatchFacts(String battingTeam, String bowlingTeam, Scorecard current, String previousBattingTeam,
                         Scorecard previous, String striker, String nonStriker, String bowler, Integer target,
                         Integer previousOverNumber, int previousOverRuns) { }
