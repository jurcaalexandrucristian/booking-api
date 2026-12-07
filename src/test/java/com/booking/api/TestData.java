package com.booking.api;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;

import com.booking.api.booking.Booking;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

public class TestData {
    public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private TestData() {
    }

    public static User user(long id, Role role) {
        User user = new User("user" + id + "@test.de", "{noop}password", "User " + id, role);
        setId(user, id);
        return user;
    }

    public static ServiceOffering service(long id, User provider, int durationMinutes) {
        ServiceOffering service = new ServiceOffering(provider, "Service " + id, null,
                durationMinutes, new BigDecimal("25.00"));
        setId(service, id);
        return service;
    }

    public static Booking booking(long id, User customer, ServiceOffering service, Instant start, Instant now) {
        Booking booking = Booking.create(customer, service, start, null, now);
        setId(booking, id);
        return booking;
    }

    public static void setId(Object entity, long id) {
        try {
            Field field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
