package com.krachelfahd.transaction.complaint;

import org.springframework.stereotype.Component;
import java.time.*;

@Component
public class BusinessCalendar {
    private static final ZoneId ZONE=ZoneId.of("Africa/Casablanca");
    public Instant addDays(Instant start,int days) {
        ZonedDateTime date=start.atZone(ZONE);
        int remaining=days;
        while (remaining>0) {
            date=date.plusDays(1);
            if (date.getDayOfWeek()!=DayOfWeek.SATURDAY && date.getDayOfWeek()!=DayOfWeek.SUNDAY) remaining--;
        }
        return date.toInstant();
    }
}
