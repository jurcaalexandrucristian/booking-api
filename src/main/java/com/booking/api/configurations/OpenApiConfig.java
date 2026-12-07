package com.booking.api.configurations;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@Configuration 
@OpenAPIDefinition (
    info = @Info (
        title = "Booking API",
        version = "1.0",
        description = "Appointment booking for small businesses: services, working hours, "
                + "availability and bookings with double-booking protection."),
    security = @SecurityRequirement (name = "bearerAuth"))
@SecurityScheme (
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT")
public class OpenApiConfig {}
