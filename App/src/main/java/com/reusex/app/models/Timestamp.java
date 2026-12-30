package com.reusex.app.models;

import java.util.Date;

/**
 * Lightweight local timestamp replacing Firebase Timestamp.
 */
public final class Timestamp implements Comparable<Timestamp> {

    private final long millis;

    public Timestamp(long millis) {
        this.millis = millis;
    }

    public Timestamp(Date date) {
        this.millis = date != null ? date.getTime() : System.currentTimeMillis();
    }

    public static Timestamp now() {
        return new Timestamp(System.currentTimeMillis());
    }

    public Date toDate() {
        return new Date(millis);
    }

    public long toMillis() {
        return millis;
    }

    @Override
    public int compareTo(Timestamp other) {
        if (other == null) return 1;
        return Long.compare(this.millis, other.millis);
    }

    public static int compareDesc(Timestamp a, Timestamp b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        return b.compareTo(a);
    }
}
