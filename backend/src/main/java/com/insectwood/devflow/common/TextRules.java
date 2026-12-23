package com.insectwood.devflow.common;

/** Rules that apply to every string received from a client. */
public final class TextRules {

    private TextRules() {
    }

    /** PostgreSQL cannot store U+0000, so it is rejected as invalid input. */
    public static boolean hasNul(String value) {
        return value.indexOf('\u0000') >= 0;
    }

    /** Length in characters (code points), which is how the database counts it. */
    public static int length(String value) {
        return value.codePointCount(0, value.length());
    }
}
