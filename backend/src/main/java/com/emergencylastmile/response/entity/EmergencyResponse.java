package com.emergencylastmile.response.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.handoff.entity.RoutePlan;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.vehicle.entity.VehicleProfile;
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

@Entity
@Table(name = "emergency_responses")
public class EmergencyResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "active_route_plan_id")
    private RoutePlan activeRoutePlan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_profile_id")
    private VehicleProfile vehicleProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ambulance_driver_id")
    private AppUser ambulanceDriver;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medical_responder_id")
    private AppUser medicalResponder;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, columnDefinition = "emergency_response_status")
    private EmergencyResponseStatus status = EmergencyResponseStatus.ASSIGNED;

    @Column(name = "dispatched_at", nullable = false)
    private Instant dispatchedAt;

    @Column(name = "arrived_at_handoff_at")
    private Instant arrivedAtHandoffAt;

    @Column(name = "arrived_on_scene_at")
    private Instant arrivedOnSceneAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "notes", columnDefinition = "text")
    private String notes;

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
        if (dispatchedAt == null) {
            dispatchedAt = now;
        }
        if (status == null) {
            status = EmergencyResponseStatus.ASSIGNED;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public RoutePlan getActiveRoutePlan() {
        return activeRoutePlan;
    }

    public void setActiveRoutePlan(RoutePlan activeRoutePlan) {
        this.activeRoutePlan = activeRoutePlan;
    }

    public VehicleProfile getVehicleProfile() {
        return vehicleProfile;
    }

    public void setVehicleProfile(VehicleProfile vehicleProfile) {
        this.vehicleProfile = vehicleProfile;
    }

    public AppUser getAmbulanceDriver() {
        return ambulanceDriver;
    }

    public void setAmbulanceDriver(AppUser ambulanceDriver) {
        this.ambulanceDriver = ambulanceDriver;
    }

    public AppUser getMedicalResponder() {
        return medicalResponder;
    }

    public void setMedicalResponder(AppUser medicalResponder) {
        this.medicalResponder = medicalResponder;
    }

    public EmergencyResponseStatus getStatus() {
        return status;
    }

    public void setStatus(EmergencyResponseStatus status) {
        this.status = status;
    }

    public Instant getDispatchedAt() {
        return dispatchedAt;
    }

    public void setDispatchedAt(Instant dispatchedAt) {
        this.dispatchedAt = dispatchedAt;
    }

    public Instant getArrivedAtHandoffAt() {
        return arrivedAtHandoffAt;
    }

    public void setArrivedAtHandoffAt(Instant arrivedAtHandoffAt) {
        this.arrivedAtHandoffAt = arrivedAtHandoffAt;
    }

    public Instant getArrivedOnSceneAt() {
        return arrivedOnSceneAt;
    }

    public void setArrivedOnSceneAt(Instant arrivedOnSceneAt) {
        this.arrivedOnSceneAt = arrivedOnSceneAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
