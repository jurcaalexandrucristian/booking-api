package com.booking.api.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.booking.api.auth.CurrentUser;
import com.booking.api.common.BookingRequest;
import com.booking.api.common.BookingResponse;
import com.booking.api.service.BookingService;

import jakarta.validation.Valid;

@RestController 
@RequestMapping ("/api/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @PreAuthorize ("hasRole('CUSTOMER')")
    public ResponseEntity<BookingResponse> createBooking(@AuthenticationPrincipal Jwt jwt, 
                                                        @Valid @RequestBody BookingRequest request) {
        BookingResponse response = bookingService.create(CurrentUser.id(jwt), request);
        return ResponseEntity.created(URI.create("api/bookings/" + response.id())).body(response);
    }

    @GetMapping ("/me")
    public List<BookingResponse> myBookings(@AuthenticationPrincipal Jwt jwt) {
        return bookingService.findForCustomer(CurrentUser.id(jwt));
    }

    @GetMapping ("/provider")
    @PreAuthorize ("hasRole('PROVIDER')")
    public List<BookingResponse> providerBookings(@AuthenticationPrincipal Jwt jwt) {
        return bookingService.findForProvider(CurrentUser.id(jwt));
    }

    @GetMapping ("/{id}")
    public BookingResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return bookingService.get(id, CurrentUser.id(jwt));
    }

    @PostMapping ("/{id}/confirm")
    @PreAuthorize ("hasAnyRole('PROVIDER', 'ADMIN')")
    public BookingResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return bookingService.confirm(id, CurrentUser.id(jwt));
    }

    @PatchMapping ("/{id}/cancel")
    public BookingResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return bookingService.cancel(id, CurrentUser.id(jwt));
    }
}
