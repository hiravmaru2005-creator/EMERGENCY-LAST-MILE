package com.emergencylastmile.vehicle.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vehicle_profiles")
public class VehicleProfile {

    private static final BigDecimal DEFAULT_INTERNAL_SPEED_MPS = new BigDecimal("5.50");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "width_meters", nullable = false, precision = 5, scale = 2)
    private BigDecimal widthMeters;

    @Column(name = "max_slope_percent", precision = 5, scale = 2)
    private BigDecimal maxSlopePercent;

    @Column(name = "default_speed_mps", nullable = false, precision = 5, scale = 2)
    private BigDecimal defaultSpeedMps = DEFAULT_INTERNAL_SPEED_MPS;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "is_active", nullable = false)
    private Boolean active = Boolean.TRUE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        if (defaultSpeedMps == null) {
            defaultSpeedMps = DEFAULT_INTERNAL_SPEED_MPS;
        }
        if (active == null) {
            active = Boolean.TRUE;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getWidthMeters() {
        return widthMeters;
    }

    public void setWidthMeters(BigDecimal widthMeters) {
        this.widthMeters = widthMeters;
    }

    public BigDecimal getMaxSlopePercent() {
        return maxSlopePercent;
    }

    public void setMaxSlopePercent(BigDecimal maxSlopePercent) {
        this.maxSlopePercent = maxSlopePercent;
    }

    public BigDecimal getDefaultSpeedMps() {
        return defaultSpeedMps;
    }

    public void setDefaultSpeedMps(BigDecimal defaultSpeedMps) {
        this.defaultSpeedMps = defaultSpeedMps;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
