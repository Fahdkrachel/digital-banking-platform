package com.krachelfahd.transaction.complaint;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessCalendarTest {

    private static final ZoneId CASABLANCA = ZoneId.of("Africa/Casablanca");
    private final BusinessCalendar calendar = new BusinessCalendar();

    @Test
    void addDays_skipsSaturdayAndSunday() {
        // Vendredi 2026-01-16 10:00 -> +2 jours ouvrés = Mardi 2026-01-20 10:00
        Instant friday = ZonedDateTime.of(2026, 1, 16, 10, 0, 0, 0, CASABLANCA).toInstant();
        Instant expectedTuesday = ZonedDateTime.of(2026, 1, 20, 10, 0, 0, 0, CASABLANCA).toInstant();

        assertThat(calendar.addDays(friday, 2)).isEqualTo(expectedTuesday);
    }

    @Test
    void addDays_addsFifteenBusinessDaysAcrossThreeWeekends() {
        // Lundi 2026-01-05 09:00 -> +15 jours ouvrés = Lundi 2026-01-26 09:00
        Instant monday = ZonedDateTime.of(2026, 1, 5, 9, 0, 0, 0, CASABLANCA).toInstant();
        Instant expected = ZonedDateTime.of(2026, 1, 26, 9, 0, 0, 0, CASABLANCA).toInstant();

        assertThat(calendar.addDays(monday, 15)).isEqualTo(expected);
    }
}
