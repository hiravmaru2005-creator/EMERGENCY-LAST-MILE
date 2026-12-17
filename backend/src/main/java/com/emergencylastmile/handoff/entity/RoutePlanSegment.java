package com.emergencylastmile.handoff.entity;

import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.locationtech.jts.geom.LineString;

@Entity
@Table(name = "route_plan_segments")
public class RoutePlanSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_plan_id", nullable = false)
    private RoutePlan routePlan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @Column(name = "sequence_no", nullable = false)
    private Integer sequenceNo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "segment_mode", nullable = false, columnDefinition = "route_segment_mode")
    private RouteSegmentMode segmentMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "graph_edge_id")
    private GraphEdge graphEdge;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_node_id")
    private GraphNode fromNode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_node_id")
    private GraphNode toNode;

    @Column(name = "geometry_snapshot", nullable = false, columnDefinition = "extensions.geometry(LineString,4326)")
    private LineString geometrySnapshot;

    @Column(name = "distance_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal distanceM;

    @Column(name = "estimated_time_s", nullable = false)
    private Integer estimatedTimeS;

    @Column(name = "instruction_text", columnDefinition = "text")
    private String instructionText;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "landmark_id")
    private Landmark landmark;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public RoutePlan getRoutePlan() {
        return routePlan;
    }

    public void setRoutePlan(RoutePlan routePlan) {
        this.routePlan = routePlan;
    }

    public GraphVersion getGraphVersion() {
        return graphVersion;
    }

    public void setGraphVersion(GraphVersion graphVersion) {
        this.graphVersion = graphVersion;
    }

    public Integer getSequenceNo() {
        return sequenceNo;
    }

    public void setSequenceNo(Integer sequenceNo) {
        this.sequenceNo = sequenceNo;
    }

    public RouteSegmentMode getSegmentMode() {
        return segmentMode;
    }

    public void setSegmentMode(RouteSegmentMode segmentMode) {
        this.segmentMode = segmentMode;
    }

    public GraphEdge getGraphEdge() {
        return graphEdge;
    }

    public void setGraphEdge(GraphEdge graphEdge) {
        this.graphEdge = graphEdge;
    }

    public GraphNode getFromNode() {
        return fromNode;
    }

    public void setFromNode(GraphNode fromNode) {
        this.fromNode = fromNode;
    }

    public GraphNode getToNode() {
        return toNode;
    }

    public void setToNode(GraphNode toNode) {
        this.toNode = toNode;
    }

    public LineString getGeometrySnapshot() {
        return geometrySnapshot;
    }

    public void setGeometrySnapshot(LineString geometrySnapshot) {
        this.geometrySnapshot = geometrySnapshot;
    }

    public BigDecimal getDistanceM() {
        return distanceM;
    }

    public void setDistanceM(BigDecimal distanceM) {
        this.distanceM = distanceM;
    }

    public Integer getEstimatedTimeS() {
        return estimatedTimeS;
    }

    public void setEstimatedTimeS(Integer estimatedTimeS) {
        this.estimatedTimeS = estimatedTimeS;
    }

    public String getInstructionText() {
        return instructionText;
    }

    public void setInstructionText(String instructionText) {
        this.instructionText = instructionText;
    }

    public Landmark getLandmark() {
        return landmark;
    }

    public void setLandmark(Landmark landmark) {
        this.landmark = landmark;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
