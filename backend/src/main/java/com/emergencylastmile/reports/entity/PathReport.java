package com.emergencylastmile.reports.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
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
@Table(name = "path_reports")
public class PathReport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by", nullable = false)
    private AppUser reportedBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graph_node_id")
    private GraphNode graphNode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graph_edge_id")
    private GraphEdge graphEdge;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "report_type", nullable = false, columnDefinition = "path_report_type")
    private PathReportType reportType;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "reported_location", columnDefinition = "extensions.geometry(Point,4326)")
    private Point reportedLocation;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, columnDefinition = "path_report_status")
    private PathReportStatus status = PathReportStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private AppUser reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_notes", columnDefinition = "text")
    private String reviewNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "applied_in_graph_version_id")
    private GraphVersion appliedInGraphVersion;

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
        if (status == null) {
            status = PathReportStatus.PENDING;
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

    public GraphVersion getGraphVersion() {
        return graphVersion;
    }

    public void setGraphVersion(GraphVersion graphVersion) {
        this.graphVersion = graphVersion;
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

    public PathReportType getReportType() {
        return reportType;
    }

    public void setReportType(PathReportType reportType) {
        this.reportType = reportType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Point getReportedLocation() {
        return reportedLocation;
    }

    public void setReportedLocation(Point reportedLocation) {
        this.reportedLocation = reportedLocation;
    }

    public PathReportStatus getStatus() {
        return status;
    }

    public void setStatus(PathReportStatus status) {
        this.status = status;
    }

    public AppUser getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(AppUser reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getReviewNotes() {
        return reviewNotes;
    }

    public void setReviewNotes(String reviewNotes) {
        this.reviewNotes = reviewNotes;
    }

    public GraphVersion getAppliedInGraphVersion() {
        return appliedInGraphVersion;
    }

    public void setAppliedInGraphVersion(GraphVersion appliedInGraphVersion) {
        this.appliedInGraphVersion = appliedInGraphVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
