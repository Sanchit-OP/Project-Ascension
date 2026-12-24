package com.ascension.journal.internal;

/** Numbers short enough to be worth writing down. */
final class Round {

    private Round() {
    }

    static double one(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    static double two(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    static double four(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
