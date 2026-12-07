package com.booking.api.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.booking.Booking;
import com.booking.api.common.BookingProperties;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.handler.NotFoundException;
import com.booking.api.repository.BookingRepository;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.schedule.TimeSlot;
import com.booking.api.schedule.WorkingHours;

@Service 
public class AvailabilityService {
    private final WorkingHoursRepository workingHoursRepository;
    private final BookingRepository bookingRepository;
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final BookingProperties bookingProperites;
    private final Clock clock;

    public AvailabilityService(WorkingHoursRepository workingHours, BookingRepository bookings, ServiceOfferingRepository services, BookingProperties properites, Clock clock) {
        this.workingHoursRepository = workingHours;
        this.bookingRepository = bookings;
        this.serviceOfferingRepository = services;
        this.bookingProperites = properites;
        this.clock = clock;
    }

    @Transactional (readOnly = true)
    public List<TimeSlot> findFreeSlots(Long providerId, Long serviceId, LocalDate date) {
        ServiceOffering service = serviceOfferingRepository.findWithProviderById(serviceId)
            .orElseThrow(() -> NotFoundException.of("Service", serviceId));
        if (!service.getProvider().getId().equals(providerId))
            throw new BusinessRuleException("This service is not offered by the provider");
        if (!service.isActive())
            return List.of();

        ZoneId zone = bookingProperites.zone();
        Duration duration = service.getDuration();
        Duration step = bookingProperites.slotStep();
        Instant now = clock.instant();

        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
        List<Booking> taken = bookingRepository.findActiveRange(providerId, dayStart, dayEnd);
        List<TimeSlot> freeSlots = new ArrayList<>();
        for (WorkingHours block : workingHoursRepository
                .findByProviderIdAndDayOfWeekOrderByStartTime(providerId, date.getDayOfWeek())) {
            ZonedDateTime blockEnd = date.atTime(block.getEndTime()).atZone(zone);
            ZonedDateTime candidate = date.atTime(block.getStartTime()).atZone(zone);

            while (!candidate.plus(duration).isAfter(blockEnd)) {
                TimeSlot slot = new TimeSlot(candidate.toInstant(), candidate.plus(duration).toInstant());
                boolean isInFuture = slot.start().isAfter(now);
                boolean clash = taken.stream()
                    .anyMatch(b -> slot.overlaps(b.getStartTime(), b.getEndTime()));
                if (isInFuture && !clash)
                    freeSlots.add(slot);
                candidate = candidate.plus(step);
            }
        }

        return freeSlots;
    }
}
