package com.booking.api.common;

import java.time.DayOfWeek;
import java.time.LocalTime;

import com.booking.api.schedule.WorkingHours;

public record WorkingHoursResponse(Long id, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {
    public static WorkingHoursResponse from(WorkingHours workingHours) {
        return new WorkingHoursResponse(workingHours.getId(), workingHours.getDayOfWeek(), workingHours.getStartTime(), workingHours.getEndTime());
    }
}
