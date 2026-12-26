package com.krikbuzz.model;

public enum ExtraType {
    NONE, WIDE, NO_BALL, BYE, LEG_BYE;

    public boolean isLegal() { return this != WIDE && this != NO_BALL; }
}
