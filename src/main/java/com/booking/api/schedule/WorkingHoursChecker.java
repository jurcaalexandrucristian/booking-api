package com.booking.api.schedule;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.booking.api.common.BookingProperties;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.repository.WorkingHoursRepository;

@Component 
public class WorkingHoursChecker {
    private final WorkingHoursRepository repository;
    private final BookingProperties bookingProperites;

    public WorkingHoursChecker(WorkingHoursRepository repository, BookingProperties properites) {
        this.repository = repository;
        this.bookingProperites = properites;
    }

    public void requireWithinWorkingHours(Long providerId, Instant start, Instant end) {
        if (!isWithinWorkingHours(providerId, start, end))
            throw new BusinessRuleException("The appointment is outside the provider's working hours");
    }

    public boolean isWithinWorkingHours(Long providerId, Instant start, Instant end) {
        ZonedDateTime localStart = start.atZone(bookingProperites.zone());
        ZonedDateTime localEnd = end.atZone(bookingProperites.zone());

        if (!localStart.toLocalDate().equals(localEnd.toLocalDate()))
            return false;

        List<WorkingHours> blocks = repository.findByProviderIdAndDayOfWeekOrderByStartTime(providerId, localStart.getDayOfWeek());
        return blocks.stream()
            .anyMatch(b -> b.covers(localStart.toLocalTime(), localEnd.toLocalTime()));
    }
}
