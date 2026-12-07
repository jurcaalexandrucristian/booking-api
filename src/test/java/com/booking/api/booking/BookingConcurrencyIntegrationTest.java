package com.booking.api.booking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.booking.api.TestcontainersConfiguration;
import com.booking.api.common.BookingRequest;
import com.booking.api.common.BookingResponse;
import com.booking.api.handler.BookingConflictException;
import com.booking.api.repository.BookingRepository;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.UserRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.schedule.WorkingHours;
import com.booking.api.service.BookingService;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.math.BigDecimal;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static com.booking.api.TestData.BERLIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs against a real PostgreSQL (Docker must be running).
 * Proves the double-booking protection holds under concurrency.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BookingConcurrencyIntegrationTest {

    @Autowired private BookingService bookingService;
    @Autowired private BookingRepository bookings;
    @Autowired private UserRepository users;
    @Autowired private ServiceOfferingRepository services;
    @Autowired private WorkingHoursRepository workingHours;

    private User provider;
    private User customerA;
    private User customerB;
    private ServiceOffering haircut;
    private Instant tenAm;

    @BeforeEach
    void setUp() {
        // Fresh provider per test, so tests never share time slots
        provider = users.save(new User(unique("provider"), "{noop}x", "Provider", Role.PROVIDER));
        customerA = users.save(new User(unique("a"), "{noop}x", "Customer A", Role.CUSTOMER));
        customerB = users.save(new User(unique("b"), "{noop}x", "Customer B", Role.CUSTOMER));
        haircut = services.save(new ServiceOffering(provider, "Haircut", null, 30, new BigDecimal("25.00")));

        LocalDate nextWeek = LocalDate.now(BERLIN).plusDays(7);
        workingHours.save(new WorkingHours(provider, nextWeek.getDayOfWeek(),
                LocalTime.of(8, 0), LocalTime.of(18, 0)));
        tenAm = nextWeek.atTime(10, 0).atZone(BERLIN).toInstant();
    }

    @Test
    void twoSimultaneousOverlappingBookings_exactlyOneSucceeds() throws Exception {
        // 10:00-10:30 and 10:15-10:45 overlap, so only one may win
        Instant tenFifteen = tenAm.plus(Duration.ofMinutes(15));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = pool.submit(attempt(customerA.getId(), tenAm, ready, go));
            Future<String> second = pool.submit(attempt(customerB.getId(), tenFifteen, ready, go));

            ready.await(5, TimeUnit.SECONDS);
            go.countDown(); // release both threads at the same moment

            List<String> results = new ArrayList<>(List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS)));

            assertThat(results).containsExactlyInAnyOrder("BOOKED", "CONFLICT");
        } finally {
            pool.shutdownNow();
        }

        List<Booking> active = bookings.findActiveRange(provider.getId(),
                tenAm.minus(Duration.ofHours(1)), tenAm.plus(Duration.ofHours(2)));
        assertThat(active).hasSize(1);
    }

    @Test
    void databaseRejectsOverlapEvenWhenServiceChecksAreBypassed() {
        Instant now = Instant.now();
        bookings.saveAndFlush(Booking.create(customerA, haircut, tenAm, null, now));

        Booking overlapping = Booking.create(customerB, haircut, tenAm.plus(Duration.ofMinutes(15)), null, now);

        assertThatThrownBy(() -> bookings.saveAndFlush(overlapping))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .hasMessageContaining("no_overlapping_bookings");
    }

    @Test
    void backToBackBookingsAreAllowed() {
        bookingService.create(customerA.getId(), new BookingRequest(haircut.getId(), tenAm, null));

        BookingResponse next = bookingService.create(customerB.getId(),
                new BookingRequest(haircut.getId(), tenAm.plus(Duration.ofMinutes(30)), null));

        assertThat(next.status()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void cancelledBookingFreesTheSlot() {
        BookingResponse first = bookingService.create(customerA.getId(),
                new BookingRequest(haircut.getId(), tenAm, null));
        bookingService.cancel(first.id(), provider.getId());

        BookingResponse second = bookingService.create(customerB.getId(),
                new BookingRequest(haircut.getId(), tenAm, null));

        assertThat(second.status()).isEqualTo(BookingStatus.PENDING);
    }

    private Callable<String> attempt(Long customerId, Instant start, CountDownLatch ready, CountDownLatch go) {
        return () -> {
            ready.countDown();
            go.await();
            try {
                bookingService.create(customerId, new BookingRequest(haircut.getId(), start, null));
                return "BOOKED";
            } catch (BookingConflictException e) {
                return "CONFLICT";
            }
        };
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.de";
    }
}
