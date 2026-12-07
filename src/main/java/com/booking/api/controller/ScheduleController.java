package com.booking.api.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.booking.api.auth.CurrentUser;
import com.booking.api.common.WorkingHoursRequest;
import com.booking.api.common.WorkingHoursResponse;
import com.booking.api.schedule.TimeSlot;
import com.booking.api.service.AvailabilityService;
import com.booking.api.service.ScheduleService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController 
public class ScheduleController {
    private final ScheduleService scheduleService;
    private final AvailabilityService availabilityService;

    public ScheduleController(ScheduleService scheduleService, AvailabilityService availabilityService) {
        this.scheduleService = scheduleService;
        this.availabilityService = availabilityService;
    }

    @GetMapping("/api/providers/{providerId}/working-hours")
    public List<WorkingHoursResponse> getWorkingHours(@PathVariable Long providerId) {
        return scheduleService.getWeek(providerId);
    }

    @PutMapping("/api/working-hours")
    @PreAuthorize("hasRole('PROVIDER')")
    public List<WorkingHoursResponse> replaceWorkinghours(@AuthenticationPrincipal Jwt jwt,
                                                    @RequestBody List<@Valid WorkingHoursRequest> workingHoursRequests) {
        return scheduleService.replaceWeek(CurrentUser.id(jwt), workingHoursRequests);
    }

    @GetMapping("/api/providers/{providerId}/availability")
    public List<TimeSlot> getAvailability(@PathVariable Long providerId, 
                                    @RequestParam @NotNull Long serviceId, 
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availabilityService.findFreeSlots(providerId, serviceId, date);
    }
}
