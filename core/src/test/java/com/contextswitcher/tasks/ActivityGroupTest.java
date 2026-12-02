package com.contextswitcher.tasks;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~activity-grouping~1]
class ActivityGroupTest {

    private static final ZoneId UTC = ZoneOffset.UTC;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    private static String bucketOf(LocalDate day) {
        return ActivityGroup.bucket(day.atTime(23, 59).toInstant(ZoneOffset.UTC).toEpochMilli(), TODAY, UTC);
    }

    @Test
    void bucketsByCalendarDay() {
        assertThat(bucketOf(TODAY)).isEqualTo("today");
        assertThat(bucketOf(TODAY.plusDays(1))).isEqualTo("today");
        assertThat(bucketOf(TODAY.minusDays(1))).isEqualTo("yesterday");
        assertThat(bucketOf(TODAY.minusDays(2))).isEqualTo("last week");
        assertThat(bucketOf(TODAY.minusDays(6))).isEqualTo("last week");
        assertThat(bucketOf(TODAY.minusDays(7))).isEqualTo("last month");
        assertThat(bucketOf(TODAY.minusDays(29))).isEqualTo("last month");
        assertThat(bucketOf(TODAY.minusMonths(1))).isEqualTo("older");
        assertThat(ActivityGroup.bucket(0, TODAY, UTC)).isEqualTo("older");
    }

    @Test
    void sortsNewestFirst() {
        TreeMap<String, Integer> buckets = new TreeMap<>(ActivityGroup.NEWEST_FIRST);
        List.of("older", "last week", "today", "last month", "yesterday").forEach(name -> buckets.put(name, 0));
        assertThat(buckets.keySet()).containsExactlyElementsOf(ActivityGroup.ORDER);
    }
}
