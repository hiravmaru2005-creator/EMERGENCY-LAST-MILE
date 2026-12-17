package com.emergencylastmile.graph.entity;

import com.emergencylastmile.common.entity.AppUser;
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
import org.locationtech.jts.geom.LineString;

@Entity
@Table(name = "graph_edges")
public class GraphEdge {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @Column(name = "edge_code", nullable = false, length = 80)
    private String edgeCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_node_id", nullable = false)
    private GraphNode sourceNode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_node_id", nullable = false)
    private GraphNode targetNode;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "edge_type", nullable = false, columnDefinition = "edge_type")
    private EdgeType edgeType;

    @Column(name = "geom", nullable = false, columnDefinition = "extensions.geometry(LineString,4326)")
    private LineString geom;

    @Column(name = "length_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal lengthM;

    @Column(name = "min_width_m", precision = 5, scale = 2)
    private BigDecimal minWidthM;

    @Column(name = "width_m", precision = 5, scale = 2)
    private BigDecimal widthM;

    @Column(name = "slope_percent", precision = 5, scale = 2)
    private BigDecimal slopePercent;

    @Column(name = "has_steps", nullable = false)
    private Boolean hasSteps = Boolean.FALSE;

    @Column(name = "vehicle_allowed", nullable = false)
    private Boolean vehicleAllowed = Boolean.FALSE;

    @Column(name = "pedestrian_allowed", nullable = false)
    private Boolean pedestrianAllowed = Boolean.TRUE;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "directionality", nullable = false, columnDefinition = "directionality")
    private Directionality directionality = Directionality.BIDIRECTIONAL;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, columnDefinition = "edge_status")
    private EdgeStatus status = EdgeStatus.OPEN;

    @Column(name = "data_source", length = 100)
    private String dataSource;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private AppUser verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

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
        if (hasSteps == null) {
            hasSteps = Boolean.FALSE;
        }
        if (vehicleAllowed == null) {
            vehicleAllowed = Boolean.FALSE;
        }
        if (pedestrianAllowed == null) {
            pedestrianAllowed = Boolean.TRUE;
        }
        if (directionality == null) {
            directionality = Directionality.BIDIRECTIONAL;
        }
        if (status == null) {
            status = EdgeStatus.OPEN;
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

    public String getEdgeCode() {
        return edgeCode;
    }

    public void setEdgeCode(String edgeCode) {
        this.edgeCode = edgeCode;
    }

    public GraphNode getSourceNode() {
        return sourceNode;
    }

    public void setSourceNode(GraphNode sourceNode) {
        this.sourceNode = sourceNode;
    }

    public GraphNode getTargetNode() {
        return targetNode;
    }

    public void setTargetNode(GraphNode targetNode) {
        this.targetNode = targetNode;
    }

    public EdgeType getEdgeType() {
        return edgeType;
    }

    public void setEdgeType(EdgeType edgeType) {
        this.edgeType = edgeType;
    }

    public LineString getGeom() {
        return geom;
    }

    public void setGeom(LineString geom) {
        this.geom = geom;
    }

    public BigDecimal getLengthM() {
        return lengthM;
    }

    public void setLengthM(BigDecimal lengthM) {
        this.lengthM = lengthM;
    }

    public BigDecimal getMinWidthM() {
        return minWidthM;
    }

    public void setMinWidthM(BigDecimal minWidthM) {
        this.minWidthM = minWidthM;
    }

    public BigDecimal getWidthM() {
        return widthM;
    }

    public void setWidthM(BigDecimal widthM) {
        this.widthM = widthM;
    }

    public BigDecimal getSlopePercent() {
        return slopePercent;
    }

    public void setSlopePercent(BigDecimal slopePercent) {
        this.slopePercent = slopePercent;
    }

    public Boolean getHasSteps() {
        return hasSteps;
    }

    public void setHasSteps(Boolean hasSteps) {
        this.hasSteps = hasSteps;
    }

    public Boolean getVehicleAllowed() {
        return vehicleAllowed;
    }

    public void setVehicleAllowed(Boolean vehicleAllowed) {
        this.vehicleAllowed = vehicleAllowed;
    }

    public Boolean getPedestrianAllowed() {
        return pedestrianAllowed;
    }

    public void setPedestrianAllowed(Boolean pedestrianAllowed) {
        this.pedestrianAllowed = pedestrianAllowed;
    }

    public Directionality getDirectionality() {
        return directionality;
    }

    public void setDirectionality(Directionality directionality) {
        this.directionality = directionality;
    }

    public EdgeStatus getStatus() {
        return status;
    }

    public void setStatus(EdgeStatus status) {
        this.status = status;
    }

    public String getDataSource() {
        return dataSource;
    }

    public void setDataSource(String dataSource) {
        this.dataSource = dataSource;
    }

    public AppUser getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(AppUser verifiedBy) {
        this.verifiedBy = verifiedBy;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
