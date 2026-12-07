package com.booking.api.booking;

import java.time.Duration;
import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.booking.api.handler.BusinessRuleException;
import com.booking.api.service.ServiceOffering;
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
import jakarta.persistence.Version;

@Entity
@Table(name = "bookings")
public class Booking {
    public static final Duration CANCELATION_DEADLINE = Duration.ofHours(24);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "customer_id", nullable = false)
    private User customer;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "provider_id", nullable = false)
    private User provider;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "service_id", nullable = false)
    private ServiceOffering service;

    @Column (name = "start_time", nullable = false)
    private Instant startTime;

    @Column (name = "end_time", nullable = false)
    private Instant endTime;

    @Enumerated (EnumType.STRING)
    @Column (nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    @Column (columnDefinition = "TEXT")
    private String notes;

    @Version
    private Long version;

    @CreationTimestamp
    @Column (name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp 
    @Column (name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Booking() {}

    protected Booking(User customer, ServiceOffering service, Instant startTime, String notes) {
        this.customer = customer;
        this.provider = service.getProvider();
        this.service = service;
        this.startTime = startTime;
        this.endTime = startTime.plus(Duration.ofMinutes(service.getDurationMinutes()));
        this.notes = notes;
    }

    public static Booking create(User customer, ServiceOffering service, Instant startTime, String notes, Instant now) {
        if (!service.isActive())
            throw new BusinessRuleException("Service offering is not active.");
        if (!startTime.isAfter(now))
            throw new BusinessRuleException("Booking start time must be in the future.");
        if (customer.getId() != null && customer.getId().equals(service.getProvider().getId()))
            throw new BusinessRuleException("Customer cannot book their own service.");
        return new Booking(customer, service, startTime, notes);
    }

    public void confirm() {
        if (status != BookingStatus.PENDING)
            throw new BusinessRuleException("Booking can only be confirmed from PENDING status.");
        status = BookingStatus.CONFIRMED;
    }

    public void cancelByCustomer(Instant now) {
        if (now.isAfter(startTime.minus(CANCELATION_DEADLINE)))
            throw new BusinessRuleException("Cannot cancel booking within 24 hours of start time.");
        cancel();
    }

    public void cancel() {
        if (status == BookingStatus.CANCELLED)
            throw new BusinessRuleException("Booking is already canceled.");
        status = BookingStatus.CANCELLED;
    }

    public boolean isActive() {
        return status != BookingStatus.CANCELLED;
    }

    public Long getId() {
        return id;
    }

    public User getCustomer() {
        return customer;
    }

    public User getProvider() {
        return provider;
    }

    public ServiceOffering getService() {
        return service;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
