package com.booking.api.schedule;

import com.booking.api.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Entity 
@Table (name = "working_hours")
public class WorkingHours {
    @Id
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "provider_id", nullable = false)
    private User provider;

    @Enumerated(EnumType.STRING)
    @Column (name = "day_of_week", nullable = false, length = 9)
    private DayOfWeek dayOfWeek;

    @Column (name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column (name = "end_time", nullable = false)
    private LocalTime endTime;

    protected WorkingHours() {}

    public WorkingHours(User provider, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {
        if (!endTime.isAfter(startTime))
            throw new IllegalArgumentException("End time must be after start time");
        this.provider = provider;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public boolean covers(LocalTime start, LocalTime end) {
        return !start.isBefore(startTime) && !end.isAfter(endTime) && end.isAfter(start);
    }

    public Long getId() {
        return id;
    }

    public User getProvider() {
        return provider;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }
}
