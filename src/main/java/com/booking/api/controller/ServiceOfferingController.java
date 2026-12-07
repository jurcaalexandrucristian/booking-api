package com.booking.api.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.booking.api.auth.CurrentUser;
import com.booking.api.common.ServiceRequest;
import com.booking.api.common.ServiceResponse;
import com.booking.api.service.OfferingService;

import jakarta.validation.Valid;

@RestController 
public class ServiceOfferingController {
    private final OfferingService offeringService;

    public ServiceOfferingController(OfferingService offeringService) {
        this.offeringService = offeringService;
    }

    @GetMapping("/api/providers/{providerId}/services")
    public List<ServiceResponse> listForProvider(@PathVariable Long providerId) {
        return offeringService.listActiveForProvider(providerId);
    }

    @PostMapping("/api/services")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ServiceResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ServiceRequest request) {
        ServiceResponse created = offeringService.create(CurrentUser.id(jwt), request);
        return ResponseEntity.created(URI.create("/api/services/" + created.id())).body(created);
    }

    @PutMapping("/api/services/{id}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ServiceResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, 
                        @Valid @RequestBody ServiceRequest request) {
        return offeringService.update(id, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/api/services/{id}")
    @PreAuthorize("hasRole('PROVIDER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        offeringService.deactivate(id, CurrentUser.id(jwt));
    }
}
