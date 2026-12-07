package com.booking.api.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import com.booking.api.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity 
@Table (name = "service_offerings")
public class ServiceOffering {
    @Id 
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn (name = "provider_id", nullable = false)
    private User provider;

    @Column (nullable = false, length = 150)
    private String name;

    @Column (columnDefinition = "TEXT")
    private String description;

    @Column (name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column (nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column (nullable = false)
    private boolean active = true;

    @CreationTimestamp 
    @Column (name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ServiceOffering() {}

    public ServiceOffering(User provider, String name, String description, int durationMinutes, BigDecimal price) {
        if (!provider.isProvider())
            throw new IllegalArgumentException("User must be a provider to create a service offering.");
        this.provider = provider;
        update(name, description, durationMinutes, price);
    }

    public void update(String name, String description, int durationMinutes, BigDecimal price) {
        if (durationMinutes <= 0 || durationMinutes > 480)
            throw new IllegalArgumentException("Duration must be between 1 and 480 minutes.");
        if (price.signum() < 0)
            throw new IllegalArgumentException("Price must be non-negative.");
        this.name = name;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.price = price;
    }

    public Duration getDuration() {
        return Duration.ofMinutes(durationMinutes);
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public Long getId() {
        return id;
    }

    public User getProvider() {
        return provider;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
