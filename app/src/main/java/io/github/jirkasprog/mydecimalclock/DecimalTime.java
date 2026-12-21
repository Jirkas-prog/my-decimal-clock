package io.github.jirkasprog.mydecimalclock;

import java.util.TimeZone;

/** One local civil-time reading, shared by both dials and their digital labels. */
public final class DecimalTime {
    public static final long DAY_MS = 86_400_000L;
    /** Tick length for the default 100-hour day. Use tickMillis for the active mode. */
    public static final long TICK_MS = DAY_MS / 10_000L;

    public final boolean tenHours;
    public final int hoursPerDay;
    public final long tickMillis;
    public final long dayMillis;
    public final double dayFraction;
    public final int ticks;

    private DecimalTime(long millis, boolean tenHours) {
        this.tenHours = tenHours;
        hoursPerDay = tenHours ? 10 : 100;
        tickMillis = tenHours ? TICK_MS * 10 : TICK_MS;
        dayMillis = millis;
        dayFraction = millis / (double) DAY_MS;
        ticks = (int) (millis / tickMillis);
    }

    /** Use the local clock face even on days when the UTC offset changes. */
    public static DecimalTime at(long epochMs) {
        return at(epochMs, false);
    }

    public static DecimalTime at(long epochMs, boolean tenHours) {
        int offset = TimeZone.getDefault().getOffset(epochMs);
        // Reduce first to avoid overflowing at either end of the epoch range.
        long local = (epochMs % DAY_MS + offset) % DAY_MS;
        return new DecimalTime(local < 0 ? local + DAY_MS : local, tenHours);
    }

    public static DecimalTime fromDayMillis(long localMillisSinceMidnight) {
        return fromDayMillis(localMillisSinceMidnight, false);
    }

    public static DecimalTime fromDayMillis(long localMillisSinceMidnight, boolean tenHours) {
        if (localMillisSinceMidnight < 0 || localMillisSinceMidnight >= DAY_MS) {
            throw new IllegalArgumentException("Expected a time within one civil day");
        }
        return new DecimalTime(localMillisSinceMidnight, tenHours);
    }

    public String decimalText() {
        char[] label = {
                digit(ticks / 1000), digit(ticks / 100), ':',
                digit(ticks / 10), ':', digit(ticks)
        };
        return tenHours ? new String(label, 1, 5) : new String(label);
    }

    public String standardText() {
        int seconds = (int) (dayMillis / 1000);
        int minutes = seconds / 60 % 60;
        int hours = seconds / 3600;
        seconds %= 60;
        return new String(new char[] {
                digit(hours / 10), digit(hours), ':',
                digit(minutes / 10), digit(minutes), ':',
                digit(seconds / 10), digit(seconds)
        });
    }

    private static char digit(int number) {
        return (char) ('0' + number % 10);
    }

    /** Milliseconds to the next tick, including the rollover to midnight. */
    public long delayMillis() {
        return tickMillis - dayMillis % tickMillis;
    }

    /** Clockwise turns from the top. Hands 0, 1 and 2 show hours, minutes and seconds. */
    public double handTurns(boolean decimal, int hand) {
        return handTurns(decimal, hand, false);
    }

    /** A half-day dial gives the decimal hour hand 50 or 5 hours per revolution. */
    public double handTurns(boolean decimal, int hand, boolean halfDay) {
        long period;
        switch (hand) {
            case 0: period = decimal && !halfDay ? DAY_MS : DAY_MS / 2; break;
            case 1: period = decimal ? 100 * tickMillis : 3_600_000L; break;
            case 2: period = decimal ? 10 * tickMillis : 60_000L; break;
            default: throw new IllegalArgumentException("Unknown clock hand");
        }
        return (dayMillis % period) / (double) period;
    }
}
