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
