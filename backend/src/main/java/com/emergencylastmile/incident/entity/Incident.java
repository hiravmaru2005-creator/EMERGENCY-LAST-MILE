package com.emergencylastmile.incident.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.landmark.entity.Landmark;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by", nullable = false)
    private AppUser reportedBy;

    @Column(name = "reported_location", nullable = false, columnDefinition = "extensions.geometry(Point,4326)")
    private Point reportedLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nearest_landmark_id")
    private Landmark nearestLandmark;

    @Column(name = "location_description", columnDefinition = "text")
    private String locationDescription;

    @Column(name = "severity", nullable = false, length = 30)
    private String severity = "HIGH";

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, columnDefinition = "incident_status")
    private IncidentStatus status = IncidentStatus.REPORTED;

    @Column(name = "pin_confirmed", nullable = false)
    private Boolean pinConfirmed = Boolean.FALSE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pin_confirmed_by")
    private AppUser pinConfirmedBy;

    @Column(name = "pin_confirmed_at")
    private Instant pinConfirmedAt;

    @Column(name = "reported_at", nullable = false)
    private Instant reportedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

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
        if (reportedAt == null) {
            reportedAt = now;
        }
        if (severity == null) {
            severity = "HIGH";
        }
        if (status == null) {
            status = IncidentStatus.REPORTED;
        }
        if (pinConfirmed == null) {
            pinConfirmed = Boolean.FALSE;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public AppUser getReportedBy() {
        return reportedBy;
    }

    public void setReportedBy(AppUser reportedBy) {
        this.reportedBy = reportedBy;
    }

    public Point getReportedLocation() {
        return reportedLocation;
    }

    public void setReportedLocation(Point reportedLocation) {
        this.reportedLocation = reportedLocation;
    }

    public Landmark getNearestLandmark() {
        return nearestLandmark;
    }

    public void setNearestLandmark(Landmark nearestLandmark) {
        this.nearestLandmark = nearestLandmark;
    }

    public String getLocationDescription() {
        return locationDescription;
    }

    public void setLocationDescription(String locationDescription) {
        this.locationDescription = locationDescription;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public Boolean getPinConfirmed() {
        return pinConfirmed;
    }

    public void setPinConfirmed(Boolean pinConfirmed) {
        this.pinConfirmed = pinConfirmed;
    }

    public AppUser getPinConfirmedBy() {
        return pinConfirmedBy;
    }

    public void setPinConfirmedBy(AppUser pinConfirmedBy) {
        this.pinConfirmedBy = pinConfirmedBy;
    }

    public Instant getPinConfirmedAt() {
        return pinConfirmedAt;
    }

    public void setPinConfirmedAt(Instant pinConfirmedAt) {
        this.pinConfirmedAt = pinConfirmedAt;
    }

    public Instant getReportedAt() {
        return reportedAt;
    }

    public void setReportedAt(Instant reportedAt) {
        this.reportedAt = reportedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
