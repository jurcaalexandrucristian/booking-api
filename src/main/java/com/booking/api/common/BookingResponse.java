package com.booking.api.common;

import java.math.BigDecimal;
import java.time.Instant;

import com.booking.api.booking.Booking;
import com.booking.api.booking.BookingStatus;

public record BookingResponse(Long id, Long serviceId, String serviceName, BigDecimal price, Long providerId,
        String providerName, Long customerId, String customerName, Instant startTime, Instant endTime, BookingStatus status, String notes) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getService().getId(), booking.getService().getName(), 
            booking.getService().getPrice(), booking.getProvider().getId(), booking.getProvider().getFullName(), 
                booking.getCustomer().getId(), booking.getCustomer().getFullName(), booking.getStartTime(), booking.getEndTime(), booking.getStatus(), booking.getNotes());
    }
}
