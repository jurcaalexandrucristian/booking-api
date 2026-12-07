package com.booking.api.booking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.booking.api.common.BookingRequest;
import com.booking.api.common.BookingResponse;
import com.booking.api.handler.BookingConflictException;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.handler.ForbiddenException;
import com.booking.api.repository.BookingRepository;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.UserRepository;
import com.booking.api.schedule.WorkingHoursChecker;
import com.booking.api.service.BookingService;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static com.booking.api.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Unit tests of BookingService with mocked repositories. */
@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    @Mock private BookingRepository bookings;
    @Mock private ServiceOfferingRepository services;
    @Mock private UserRepository users;
    @Mock private WorkingHoursChecker workingHours;

    private BookingService bookingService;

    private final User provider = user(1, Role.PROVIDER);
    private final User customer = user(2, Role.CUSTOMER);
    private final User otherCustomer = user(3, Role.CUSTOMER);
    private final ServiceOffering haircut = service(10, provider, 30);
    private final Instant start = NOW.plus(Duration.ofDays(2));
    private final Instant end = start.plus(Duration.ofMinutes(30));

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        bookingService = new BookingService(bookings, services, users, workingHours, clock);
    }

    // ---------------------------------------------------------------- create

    @Test
    void createsBookingWhenSlotIsFree() {
        givenCustomerAndService();
        when(bookings.existsActiveOverlapping(1L, start, end)).thenReturn(false);
        when(bookings.saveAndFlush(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.create(2L, new BookingRequest(10L, start, "hi"));

        assertThat(response.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.startTime()).isEqualTo(start);
        assertThat(response.endTime()).isEqualTo(end);
        assertThat(response.providerId()).isEqualTo(1L);
        verify(workingHours).requireWithinWorkingHours(1L, start, end);
    }

    @Test
    void rejectsBookingOutsideWorkingHours() {
        givenCustomerAndService();
        doThrow(new BusinessRuleException("outside working hours"))
                .when(workingHours).requireWithinWorkingHours(1L, start, end);

        assertThatThrownBy(() -> bookingService.create(2L, new BookingRequest(10L, start, null)))
                .isInstanceOf(BusinessRuleException.class);
        verify(bookings, never()).saveAndFlush(any());
    }

    @Test
    void rejectsBookingWhenOverlapIsFound() {
        givenCustomerAndService();
        when(bookings.existsActiveOverlapping(1L, start, end)).thenReturn(true);

        assertThatThrownBy(() -> bookingService.create(2L, new BookingRequest(10L, start, null)))
                .isInstanceOf(BookingConflictException.class);
        verify(bookings, never()).saveAndFlush(any());
    }

    @Test
    void translatesDatabaseOverlapViolationIntoConflict() {
        // Simulates the race: the pre-check passed, but another request committed first
        givenCustomerAndService();
        when(bookings.existsActiveOverlapping(1L, start, end)).thenReturn(false);
        when(bookings.saveAndFlush(any(Booking.class))).thenThrow(new DataIntegrityViolationException(
                "could not execute statement",
                new RuntimeException("ERROR: conflicting key value violates exclusion constraint "
                        + "\"no_overlapping_bookings\"")));

        assertThatThrownBy(() -> bookingService.create(2L, new BookingRequest(10L, start, null)))
                .isInstanceOf(BookingConflictException.class);
    }

    @Test
    void rethrowsOtherDatabaseErrors() {
        givenCustomerAndService();
        when(bookings.existsActiveOverlapping(1L, start, end)).thenReturn(false);
        when(bookings.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("foreign key violation"));

        assertThatThrownBy(() -> bookingService.create(2L, new BookingRequest(10L, start, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------------------------------------------------------------- confirm / cancel

    @Test
    void providerConfirmsOwnBooking() {
        Booking booking = givenExistingBooking(start);
        when(users.findById(1L)).thenReturn(Optional.of(provider));

        BookingResponse response = bookingService.confirm(booking.getId(), 1L);

        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void otherProviderCannotConfirm() {
        Booking booking = givenExistingBooking(start);
        User otherProvider = user(9, Role.PROVIDER);
        when(users.findById(9L)).thenReturn(Optional.of(otherProvider));

        assertThatThrownBy(() -> bookingService.confirm(booking.getId(), 9L))
                .isInstanceOf(ForbiddenException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void customerCannotCancelWithin24Hours() {
        Booking booking = givenExistingBooking(NOW.plus(Duration.ofHours(2)));
        when(users.findById(2L)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> bookingService.cancel(booking.getId(), 2L))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void providerCanCancelAtAnyTime() {
        Booking booking = givenExistingBooking(NOW.plus(Duration.ofHours(2)));
        when(users.findById(1L)).thenReturn(Optional.of(provider));

        BookingResponse response = bookingService.cancel(booking.getId(), 1L);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void strangerCannotCancel() {
        Booking booking = givenExistingBooking(start);
        when(users.findById(3L)).thenReturn(Optional.of(otherCustomer));

        assertThatThrownBy(() -> bookingService.cancel(booking.getId(), 3L))
                .isInstanceOf(ForbiddenException.class);
    }

    // ---------------------------------------------------------------- helpers

    private void givenCustomerAndService() {
        when(users.findById(2L)).thenReturn(Optional.of(customer));
        when(services.findWithProviderById(10L)).thenReturn(Optional.of(haircut));
    }

    private Booking givenExistingBooking(Instant bookingStart) {
        Booking booking = booking(100, customer, haircut, bookingStart, NOW);
        when(bookings.findDetailedById(100L)).thenReturn(Optional.of(booking));
        return booking;
    }
}
