package com.booking.api.auth;

import java.time.Instant;

import com.booking.api.user.Role;

public record AuthResponse(String accessToken, String tokenType, Instant expiredAt, Long userId, Role role) {}
