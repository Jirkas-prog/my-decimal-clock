package io.github.jirkasprog.mydecimalclock;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/** Standalone Java 8 test runner. No Android classes or test framework required. */
public final class DecimalTimeTest {
    private static int checks;

    private static void check(boolean value, String message) {
        ++checks;
        if (!value) throw new AssertionError(message);
    }

    private static void close(double actual, double expected) {
        check(Math.abs(actual - expected) < 1e-12, "Incorrect hand or day fraction");
    }

    private static void reading(DecimalTime time, String decimal, String standard) {
        check(decimal.equals(time.decimalText()), "Expected decimal time " + decimal);
        check(standard.equals(time.standardText()), "Expected standard time " + standard);
    }

    private static void invalid(Runnable scenario) {
        try {
            scenario.run();
        } catch (IllegalArgumentException expected) {
            ++checks;
            return;
        }
        throw new AssertionError("Invalid input accepted");
    }

    private static long utc(int year, int month, int day, int hour, int minute) {
        Calendar clock = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        clock.clear();
        clock.set(year, month - 1, day, hour, minute, 0);
        return clock.getTimeInMillis();
    }

    private static void zoneTests() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            reading(DecimalTime.at(-1), "99:9:9", "23:59:59");
            reading(DecimalTime.at(0), "00:0:0", "00:00:00");
            reading(DecimalTime.at(-1, true), "9:9:9", "23:59:59");
            reading(DecimalTime.at(0, true), "0:0:0", "00:00:00");
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kathmandu"));
            reading(DecimalTime.at(utc(2026, 12, 21, 18, 15)), "00:0:0", "00:00:00");
            TimeZone.setDefault(TimeZone.getTimeZone("America/St_Johns"));
            reading(DecimalTime.at(utc(2026, 12, 21, 3, 29)), "99:9:3", "23:59:00");
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"));
            long spring = utc(2026, 3, 29, 1, 0);
            reading(DecimalTime.at(spring - 1), "08:3:3", "01:59:59");
            reading(DecimalTime.at(spring), "12:5:0", "03:00:00");
            reading(DecimalTime.at(spring - 1, true), "0:8:3", "01:59:59");
            reading(DecimalTime.at(spring, true), "1:2:5", "03:00:00");
            long autumn = utc(2026, 10, 25, 1, 30);
            DecimalTime earlier = DecimalTime.at(autumn - 3_600_000);
            DecimalTime later = DecimalTime.at(autumn);
            reading(later, "10:4:1", "02:30:00");
            check(earlier.dayMillis == later.dayMillis, "Repeated wall time must agree");
            reading(DecimalTime.at(autumn - 3_600_000, true), "1:0:4", "02:30:00");
            reading(DecimalTime.at(autumn, true), "1:0:4", "02:30:00");
        } finally {
            TimeZone.setDefault(original);
        }
    }

    private static void hands() {
        DecimalTime midday = DecimalTime.fromDayMillis(43_200_000);
        close(midday.dayFraction, 0.5);
        close(midday.handTurns(true, 0), 0.5);
        close(midday.handTurns(false, 0), 0);
        DecimalTime decimal = DecimalTime.fromDayMillis(1_075_680);
        reading(decimal, "01:2:4", "00:17:55");
        close(decimal.handTurns(true, 0), 0.01245);
        close(decimal.handTurns(true, 1), 0.245);
        close(decimal.handTurns(true, 2), 0.45);
        DecimalTime standard = DecimalTime.fromDayMillis(11_730_500);
        reading(standard, "13:5:7", "03:15:30");
        close(standard.handTurns(false, 0), (3 + (15 + 30.5 / 60) / 60) / 12);
        close(standard.handTurns(false, 1), (15 + 30.5 / 60) / 60);
        close(standard.handTurns(false, 2), 30.5 / 60);
        DecimalTime ten = DecimalTime.fromDayMillis(10_756_800, true);
        reading(ten, "1:2:4", "02:59:16");
        close(ten.handTurns(true, 0), 0.1245);
        close(ten.handTurns(true, 1), 0.245);
        close(ten.handTurns(true, 2), 0.45);
        for (boolean tenHours : new boolean[] {false, true}) {
            rollovers(tenHours, false, 43_200_000, 3_600_000, 60_000);
            halfDayDials(tenHours);
        }
        rollovers(false, true, 86_400_000, 864_000, 86_400);
        rollovers(true, true, 86_400_000, 8_640_000, 864_000);
    }

    private static void halfDayDials(boolean tenHours) {
        long[] samples = {0, 1, 1_075_680, 10_756_800, 21_600_000, 43_199_999,
                43_200_000, 43_200_001, 53_956_800, 64_800_000, 86_399_999};
        for (long millis : samples) {
            DecimalTime t = DecimalTime.fromDayMillis(millis, tenHours);
            String decimalLabel = t.decimalText();
            String standardLabel = t.standardText();
            double fullTurn = millis / 86_400_000.0;
            double halfTurn = t.handTurns(true, 0, true);
            check(halfTurn >= 0 && halfTurn < 1, "Half-day hand outside one revolution");
            close(halfTurn, 2 * fullTurn % 1);
            close(t.handTurns(true, 0, false), fullTurn);
            close(t.handTurns(true, 0), fullTurn);
            for (int hand = 0; hand < 3; hand++) {
                close(t.handTurns(false, hand, true), t.handTurns(false, hand));
                if (hand != 0) close(t.handTurns(true, hand, true), t.handTurns(true, hand));
            }
            close(t.dayFraction, fullTurn);
            reading(t, decimalLabel, standardLabel);
        }
        DecimalTime noon = DecimalTime.fromDayMillis(43_200_000, tenHours);
        close(noon.handTurns(true, 0, true), 0);
        reading(noon, tenHours ? "5:0:0" : "50:0:0", "12:00:00");
    }

    private static void rollovers(boolean tenHours, boolean decimal, long... periods) {
        for (int hand = 0; hand < 3; hand++) {
            long period = periods[hand];
            for (long end = period; end <= 86_400_000; end += period) {
                close(DecimalTime.fromDayMillis(end - 1, tenHours).handTurns(decimal, hand),
                        1 - 1.0 / period);
                close(DecimalTime.fromDayMillis(end % 86_400_000, tenHours).handTurns(decimal, hand), 0);
            }
        }
    }

    private static void wholeDay(boolean tenHours) {
        int hours = tenHours ? 10 : 100;
        int hourDigits = tenHours ? 1 : 2;
        long tick = tenHours ? 86_400L : 8640L;
        double previous = -1;
        for (int i = 0; i < hours * 100; ++i) {
            long start = i * tick;
            DecimalTime first = DecimalTime.fromDayMillis(start, tenHours);
            DecimalTime last = DecimalTime.fromDayMillis(start + tick - 1, tenHours);
            check(first.tenHours == tenHours && first.hoursPerDay == hours
                    && first.tickMillis == tick, "Wrong mode");
            check(first.ticks == i && last.ticks == i, "Wrong decimal boundary");
            check(first.delayMillis() == tick && last.delayMillis() == 1, "Wrong tick delay");
            check(first.dayFraction > previous && last.dayFraction > first.dayFraction
                    && last.dayFraction < 1, "Non-monotonic civil day");
            previous = last.dayFraction;
            String text = first.decimalText();
            check(text.length() == hourDigits + 4 && text.charAt(hourDigits) == ':'
                    && text.charAt(hourDigits + 2) == ':'
                    && Integer.parseInt(text.replace(":", "")) == i, "Invalid decimal label");
        }
        for (int i = 0; i < 86_400; ++i) {
            DecimalTime t = DecimalTime.fromDayMillis(i * 1000L, tenHours);
            String text = t.standardText();
            check(text.length() == 8 && text.charAt(2) == ':' && text.charAt(5) == ':'
                    && Integer.parseInt(text.substring(0, 2)) == i / 3600
                    && Integer.parseInt(text.substring(3, 5)) == i / 60 % 60
                    && Integer.parseInt(text.substring(6)) == i % 60, "Invalid standard label");
        }
    }

    public static void main(String[] args) {
        reading(DecimalTime.fromDayMillis(0), "00:0:0", "00:00:00");
        reading(DecimalTime.fromDayMillis(8_639), "00:0:0", "00:00:08");
        reading(DecimalTime.fromDayMillis(8_640), "00:0:1", "00:00:08");
        reading(DecimalTime.fromDayMillis(86_400), "00:1:0", "00:01:26");
        reading(DecimalTime.fromDayMillis(864_000), "01:0:0", "00:14:24");
        reading(DecimalTime.fromDayMillis(21_600_000), "25:0:0", "06:00:00");
        reading(DecimalTime.fromDayMillis(43_200_000), "50:0:0", "12:00:00");
        reading(DecimalTime.fromDayMillis(64_800_000), "75:0:0", "18:00:00");
        reading(DecimalTime.fromDayMillis(86_399_999), "99:9:9", "23:59:59");
        reading(DecimalTime.fromDayMillis(0, true), "0:0:0", "00:00:00");
        reading(DecimalTime.fromDayMillis(86_399, true), "0:0:0", "00:01:26");
        reading(DecimalTime.fromDayMillis(86_400, true), "0:0:1", "00:01:26");
        reading(DecimalTime.fromDayMillis(864_000, true), "0:1:0", "00:14:24");
        reading(DecimalTime.fromDayMillis(8_640_000, true), "1:0:0", "02:24:00");
        reading(DecimalTime.fromDayMillis(43_200_000, true), "5:0:0", "12:00:00");
        reading(DecimalTime.fromDayMillis(86_313_600, true), "9:9:9", "23:58:33");
        reading(DecimalTime.fromDayMillis(86_399_999, true), "9:9:9", "23:59:59");
        invalid(() -> DecimalTime.fromDayMillis(-1, true));
        invalid(() -> DecimalTime.fromDayMillis(86_400_000, true));
        invalid(() -> DecimalTime.fromDayMillis(-1));
        invalid(() -> DecimalTime.fromDayMillis(86_400_000));
        invalid(() -> DecimalTime.fromDayMillis(0).handTurns(false, 3));
        invalid(() -> DecimalTime.fromDayMillis(0).handTurns(true, -1));
        wholeDay(false);
        wholeDay(true);
        hands();
        zoneTests();
        System.out.println("DecimalTimeTest passed " + checks + " checks.");
    }
}
