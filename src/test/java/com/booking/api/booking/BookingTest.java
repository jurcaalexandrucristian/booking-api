package com.booking.api.booking;

import org.junit.jupiter.api.Test;

import com.booking.api.handler.BusinessRuleException;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.time.Duration;
import java.time.Instant;

import static com.booking.api.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure unit tests of the booking rules inside the entity. No Spring, no database. */
class BookingTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    private final User provider = user(1, Role.PROVIDER);
    private final User customer = user(2, Role.CUSTOMER);
    private final ServiceOffering haircut = service(10, provider, 30);

    @Test
    void endTimeIsStartPlusServiceDuration() {
        Instant start = NOW.plus(Duration.ofDays(3));

        Booking booking = Booking.create(customer, haircut, start, "first visit", NOW);

        assertThat(booking.getEndTime()).isEqualTo(start.plus(Duration.ofMinutes(30)));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(booking.getProvider()).isSameAs(provider);
    }

    @Test
    void rejectsStartInThePast() {
        assertThatThrownBy(() -> Booking.create(customer, haircut, NOW.minusSeconds(60), null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("future");
    }

    @Test
    void rejectsInactiveService() {
        haircut.deactivate();

        assertThatThrownBy(() -> Booking.create(customer, haircut, NOW.plus(Duration.ofDays(1)), null, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void providerCannotBookOwnService() {
        assertThatThrownBy(() -> Booking.create(provider, haircut, NOW.plus(Duration.ofDays(1)), null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("own services");
    }

    @Test
    void confirmWorksOnlyOnce() {
        Booking booking = Booking.create(customer, haircut, NOW.plus(Duration.ofDays(1)), null, NOW);

        booking.confirm();

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThatThrownBy(booking::confirm).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void customerCanCancelMoreThan24HoursBefore() {
        Booking booking = Booking.create(customer, haircut, NOW.plus(Duration.ofHours(25)), null, NOW);

        booking.cancelByCustomer(NOW);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.isActive()).isFalse();
    }

    @Test
    void customerCannotCancelWithin24Hours() {
        Booking booking = Booking.create(customer, haircut, NOW.plus(Duration.ofHours(23)), null, NOW);

        assertThatThrownBy(() -> booking.cancelByCustomer(NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("24 hours");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void cannotCancelTwice() {
        Booking booking = Booking.create(customer, haircut, NOW.plus(Duration.ofDays(2)), null, NOW);
        booking.cancel();

        assertThatThrownBy(booking::cancel).isInstanceOf(BusinessRuleException.class);
    }
}
