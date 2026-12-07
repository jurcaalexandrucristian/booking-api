package com.booking.api.common;

import java.time.Instant;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BookingRequest(@NotNull Long serviceId, @NotNull @Future Instant startTime, @Size (max = 1000) String notes) {}
