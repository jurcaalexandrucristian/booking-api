package com.booking.api.common;

import java.math.BigDecimal;

import com.booking.api.service.ServiceOffering;

public record ServiceResponse(Long id, Long providerId, String name, String description, int durationMinutes, BigDecimal price, boolean isActive) {
    public static ServiceResponse from(ServiceOffering serviceOffering) {
        return new ServiceResponse(serviceOffering.getId(), serviceOffering.getProvider().getId(), serviceOffering.getName(), serviceOffering.getDescription(), serviceOffering.getDurationMinutes(), serviceOffering.getPrice(), serviceOffering.isActive());
    }
}
