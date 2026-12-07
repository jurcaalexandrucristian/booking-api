package com.booking.api.common;

import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties (prefix = "booking")
public record BookingProperties(@DefaultValue ("Europe/Berlin") String timeZone, @DefaultValue ("15m") Duration slotStep) {
    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }
}
