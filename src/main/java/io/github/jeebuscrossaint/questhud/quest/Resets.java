package io.github.jeebuscrossaint.questhud.quest;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Quest reset boundaries. Hypixel runs on US Eastern time: dailies reset at
 * midnight, weeklies at midnight going into Friday, monthlies on the 1st.
 */
final class Resets {
    private static final ZoneId HYPIXEL = ZoneId.of("America/New_York");

    private Resets() {
    }

    /**
     * Player data keeps challenge completions in twelve rotating buckets,
     * day_a .. day_l, one per day counted from this instant (midnight Eastern,
     * 2015-10-11). From Hypixel staff on the forums, 2017.
     */
    private static final long CHALLENGE_EPOCH = 1444536000000L;
    private static final String DAY_LETTERS = "abcdefghijkl";

    static String challengeDayKey(long nowMillis) {
        long days = (nowMillis - CHALLENGE_EPOCH) / 86_400_000L;
        return "day_" + DAY_LETTERS.charAt((int) (days % DAY_LETTERS.length()));
    }

    /** Epoch millis when the current period of {@code p} began. */
    static long periodStart(QuestDefinitions.Period p, long nowMillis) {
        ZonedDateTime now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMillis), HYPIXEL);
        ZonedDateTime midnight = now.toLocalDate().atStartOfDay(HYPIXEL);
        switch (p) {
            case DAILY:
                return midnight.toInstant().toEpochMilli();
            case WEEKLY:
                return midnight.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY)).toInstant().toEpochMilli();
            case MONTHLY:
                return midnight.withDayOfMonth(1).toInstant().toEpochMilli();
            default:
                return 0L;
        }
    }
}
