package com.emergencylastmile.graph.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.VerificationStatus;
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
@Table(name = "graph_nodes")
public class GraphNode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @Column(name = "node_code", nullable = false, length = 80)
    private String nodeCode;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "node_type", nullable = false, columnDefinition = "graph_node_type")
    private GraphNodeType nodeType;

    @Column(name = "geom", nullable = false, columnDefinition = "extensions.geometry(Point,4326)")
    private Point geom;

    @Column(name = "is_handoff_allowed", nullable = false)
    private Boolean handoffAllowed = Boolean.FALSE;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "handoff_verification_status", nullable = false, columnDefinition = "verification_status")
    private VerificationStatus handoffVerificationStatus = VerificationStatus.UNVERIFIED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handoff_verified_by")
    private AppUser handoffVerifiedBy;

    @Column(name = "handoff_verified_at")
    private Instant handoffVerifiedAt;

    @Column(name = "verified_road_width_m", precision = 5, scale = 2)
    private BigDecimal verifiedRoadWidthM;

    @Column(name = "has_verified_junction_shoulder", nullable = false)
    private Boolean hasVerifiedJunctionShoulder = Boolean.FALSE;

    @Column(name = "high_congestion", nullable = false)
    private Boolean highCongestion = Boolean.FALSE;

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
        if (handoffAllowed == null) {
            handoffAllowed = Boolean.FALSE;
        }
        if (handoffVerificationStatus == null) {
            handoffVerificationStatus = VerificationStatus.UNVERIFIED;
        }
        if (hasVerifiedJunctionShoulder == null) {
            hasVerifiedJunctionShoulder = Boolean.FALSE;
        }
        if (highCongestion == null) {
            highCongestion = Boolean.FALSE;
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

    public String getNodeCode() {
        return nodeCode;
    }

    public void setNodeCode(String nodeCode) {
        this.nodeCode = nodeCode;
    }

    public GraphNodeType getNodeType() {
        return nodeType;
    }

    public void setNodeType(GraphNodeType nodeType) {
        this.nodeType = nodeType;
    }

    public Point getGeom() {
        return geom;
    }

    public void setGeom(Point geom) {
        this.geom = geom;
    }

    public Boolean getHandoffAllowed() {
        return handoffAllowed;
    }

    public void setHandoffAllowed(Boolean handoffAllowed) {
        this.handoffAllowed = handoffAllowed;
    }

    public VerificationStatus getHandoffVerificationStatus() {
        return handoffVerificationStatus;
    }

    public void setHandoffVerificationStatus(VerificationStatus handoffVerificationStatus) {
        this.handoffVerificationStatus = handoffVerificationStatus;
    }

    public AppUser getHandoffVerifiedBy() {
        return handoffVerifiedBy;
    }

    public void setHandoffVerifiedBy(AppUser handoffVerifiedBy) {
        this.handoffVerifiedBy = handoffVerifiedBy;
    }

    public Instant getHandoffVerifiedAt() {
        return handoffVerifiedAt;
    }

    public void setHandoffVerifiedAt(Instant handoffVerifiedAt) {
        this.handoffVerifiedAt = handoffVerifiedAt;
    }

    public BigDecimal getVerifiedRoadWidthM() {
        return verifiedRoadWidthM;
    }

    public void setVerifiedRoadWidthM(BigDecimal verifiedRoadWidthM) {
        this.verifiedRoadWidthM = verifiedRoadWidthM;
    }

    public Boolean getHasVerifiedJunctionShoulder() {
        return hasVerifiedJunctionShoulder;
    }

    public void setHasVerifiedJunctionShoulder(Boolean hasVerifiedJunctionShoulder) {
        this.hasVerifiedJunctionShoulder = hasVerifiedJunctionShoulder;
    }

    public Boolean getHighCongestion() {
        return highCongestion;
    }

    public void setHighCongestion(Boolean highCongestion) {
        this.highCongestion = highCongestion;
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
