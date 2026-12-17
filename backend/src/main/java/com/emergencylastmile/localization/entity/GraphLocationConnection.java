package com.emergencylastmile.localization.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
import com.emergencylastmile.incident.entity.Incident;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "graph_location_connections")
public class GraphLocationConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "connection_target_type", nullable = false, columnDefinition = "connection_target_type")
    private ConnectionTargetType connectionTargetType;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "access_mode", nullable = false, columnDefinition = "access_mode")
    private AccessMode accessMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graph_node_id")
    private GraphNode graphNode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graph_edge_id")
    private GraphEdge graphEdge;

    @Column(name = "edge_fraction", precision = 7, scale = 6)
    private BigDecimal edgeFraction;

    @Column(name = "snapped_location", nullable = false, columnDefinition = "extensions.geometry(Point,4326)")
    private Point snappedLocation;

    @Column(name = "snap_distance_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal snapDistanceM;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "confirmation_status", nullable = false, columnDefinition = "confirmation_status")
    private ConfirmationStatus confirmationStatus = ConfirmationStatus.UNCONFIRMED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by")
    private AppUser confirmedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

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
        if (confirmationStatus == null) {
            confirmationStatus = ConfirmationStatus.UNCONFIRMED;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public GraphVersion getGraphVersion() {
        return graphVersion;
    }

    public void setGraphVersion(GraphVersion graphVersion) {
        this.graphVersion = graphVersion;
    }

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public ConnectionTargetType getConnectionTargetType() {
        return connectionTargetType;
    }

    public void setConnectionTargetType(ConnectionTargetType connectionTargetType) {
        this.connectionTargetType = connectionTargetType;
    }

    public AccessMode getAccessMode() {
        return accessMode;
    }

    public void setAccessMode(AccessMode accessMode) {
        this.accessMode = accessMode;
    }

    public GraphNode getGraphNode() {
        return graphNode;
    }

    public void setGraphNode(GraphNode graphNode) {
        this.graphNode = graphNode;
    }

    public GraphEdge getGraphEdge() {
        return graphEdge;
    }

    public void setGraphEdge(GraphEdge graphEdge) {
        this.graphEdge = graphEdge;
    }

    public BigDecimal getEdgeFraction() {
        return edgeFraction;
    }

    public void setEdgeFraction(BigDecimal edgeFraction) {
        this.edgeFraction = edgeFraction;
    }

    public Point getSnappedLocation() {
        return snappedLocation;
    }

    public void setSnappedLocation(Point snappedLocation) {
        this.snappedLocation = snappedLocation;
    }

    public BigDecimal getSnapDistanceM() {
        return snapDistanceM;
    }

    public void setSnapDistanceM(BigDecimal snapDistanceM) {
        this.snapDistanceM = snapDistanceM;
    }

    public ConfirmationStatus getConfirmationStatus() {
        return confirmationStatus;
    }

    public void setConfirmationStatus(ConfirmationStatus confirmationStatus) {
        this.confirmationStatus = confirmationStatus;
    }

    public AppUser getConfirmedBy() {
        return confirmedBy;
    }

    public void setConfirmedBy(AppUser confirmedBy) {
        this.confirmedBy = confirmedBy;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(Instant confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
