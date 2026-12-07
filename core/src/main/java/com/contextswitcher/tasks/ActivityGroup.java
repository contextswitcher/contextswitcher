package com.contextswitcher.tasks;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/// The bucket a task files under when the task list groups by activity: how
/// long ago its file last changed, in calendar days of the local time zone.
// [impl->dsn~activity-grouping~1]
public final class ActivityGroup {

    /// The buckets, newest first; also their display order.
    public static final List<String> ORDER = List.of("today", "yesterday", "last week", "last month", "older");

    /// Buckets in [#ORDER].
    public static final Comparator<String> NEWEST_FIRST = Comparator.comparingInt(ORDER::indexOf);

    private ActivityGroup() {
    }

    /// The modification time an automatic suspend leaves on a task file: when
    /// its chat went quiet (`nowMillis` less `idleSeconds`), or the file's
    /// previous time if that is later (the notes were edited since). The
    /// suspend is no work on the task, so it must not move it to "today".
    // [impl->dsn~auto-suspend-keeps-activity~1]
    public static long autoSuspendedMillis(long previousMillis, long nowMillis, long idleSeconds) {
        return Math.max(previousMillis, nowMillis - idleSeconds * 1000L);
    }

    /// The bucket for a task last modified at `modifiedMillis` (0: unknown,
    /// files as "older"), seen on `today` in `zone`.
    public static String bucket(long modifiedMillis, LocalDate today, ZoneId zone) {
        LocalDate day = LocalDate.ofInstant(Instant.ofEpochMilli(modifiedMillis), zone);
        if (!day.isBefore(today)) {
            return "today";
        }
        if (day.equals(today.minusDays(1))) {
            return "yesterday";
        }
        if (day.isAfter(today.minusWeeks(1))) {
            return "last week";
        }
        if (day.isAfter(today.minusMonths(1))) {
            return "last month";
        }
        return "older";
    }
}
