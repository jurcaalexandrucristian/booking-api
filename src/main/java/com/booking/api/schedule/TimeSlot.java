package com.booking.api.schedule;

import java.time.Instant;

public record TimeSlot(Instant start, Instant end) {
    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && end.isAfter(otherStart);
    }
}
