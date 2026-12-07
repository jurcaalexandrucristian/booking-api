package com.booking.api.schedule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.booking.api.booking.Booking;
import com.booking.api.common.BookingProperties;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.repository.BookingRepository;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.service.AvailabilityService;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.time.*;
import java.util.List;
import java.util.Optional;

import static com.booking.api.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    private static final LocalDate FRIDAY = LocalDate.of(2027, 1, 15);
    private static final BookingProperties PROPS = new BookingProperties("Europe/Berlin", Duration.ofMinutes(15));

    @Mock private WorkingHoursRepository workingHours;
    @Mock private BookingRepository bookings;
    @Mock private ServiceOfferingRepository services;

    private final User provider = user(1, Role.PROVIDER);
    private final User customer = user(2, Role.CUSTOMER);
    private final ServiceOffering haircut = service(10, provider, 30);

    /** Friday 09:00-10:00 and 14:00-14:45 */
    private final List<WorkingHours> fridayHours = List.of(
            new WorkingHours(provider, DayOfWeek.FRIDAY, LocalTime.of(9, 0), LocalTime.of(10, 0)),
            new WorkingHours(provider, DayOfWeek.FRIDAY, LocalTime.of(14, 0), LocalTime.of(14, 45)));

    @Test
    void skipsSlotsThatOverlapExistingBookings() {
        Instant now = Instant.parse("2027-01-01T00:00:00Z");
        Booking existing = booking(100, customer, haircut, berlin(9, 15), now); // 09:15-09:45
        givenSchedule(List.of(existing));

        List<LocalTime> free = freeStartTimes(now);

        // Morning: 09:00, 09:15 and 09:30 all clash with 09:15-09:45; 09:45 would end after 10:00
        assertThat(free).containsExactly(LocalTime.of(14, 0), LocalTime.of(14, 15));
    }

    @Test
    void skipsSlotsInThePast() {
        Instant now = berlin(9, 20);
        givenSchedule(List.of());

        List<LocalTime> free = freeStartTimes(now);

        assertThat(free).containsExactly(LocalTime.of(9, 30), LocalTime.of(14, 0), LocalTime.of(14, 15));
    }

    @Test
    void rejectsServiceOfAnotherProvider() {
        when(services.findWithProviderById(10L)).thenReturn(Optional.of(haircut));
        AvailabilityService service = newService(Instant.parse("2027-01-01T00:00:00Z"));

        assertThatThrownBy(() -> service.findFreeSlots(99L, 10L, FRIDAY))
                .isInstanceOf(BusinessRuleException.class);
    }

    private void givenSchedule(List<Booking> existingBookings) {
        when(services.findWithProviderById(10L)).thenReturn(Optional.of(haircut));
        when(workingHours.findByProviderIdAndDayOfWeekOrderByStartTime(1L, DayOfWeek.FRIDAY))
                .thenReturn(fridayHours);
        when(bookings.findActiveRange(eq(1L), any(), any())).thenReturn(existingBookings);
    }

    private List<LocalTime> freeStartTimes(Instant now) {
        return newService(now).findFreeSlots(1L, 10L, FRIDAY).stream()
                .map(slot -> slot.start().atZone(BERLIN).toLocalTime())
                .toList();
    }

    private AvailabilityService newService(Instant now) {
        return new AvailabilityService(workingHours, bookings, services, PROPS, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static Instant berlin(int hour, int minute) {
        return FRIDAY.atTime(hour, minute).atZone(BERLIN).toInstant();
    }
}
