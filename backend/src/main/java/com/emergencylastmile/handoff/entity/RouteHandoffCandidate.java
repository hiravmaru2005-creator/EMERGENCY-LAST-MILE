package com.emergencylastmile.handoff.entity;

import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Table(name = "route_handoff_candidates")
public class RouteHandoffCandidate {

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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_node_id", nullable = false)
    private GraphNode graphNode;

    @Column(name = "vehicle_distance_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal vehicleDistanceM;

    @Column(name = "vehicle_time_s", nullable = false)
    private Integer vehicleTimeS;

    @Column(name = "handoff_penalty_s", nullable = false)
    private Integer handoffPenaltyS = 0;

    @Column(name = "pedestrian_distance_m", nullable = false, precision = 10, scale = 2)
    private BigDecimal pedestrianDistanceM;

    @Column(name = "pedestrian_time_s", nullable = false)
    private Integer pedestrianTimeS;

    @Column(name = "total_cost_s", nullable = false)
    private Integer totalCostS;

    @Column(name = "candidate_rank", nullable = false)
    private Integer candidateRank;

    @Column(name = "is_selected", nullable = false)
    private Boolean selected = Boolean.FALSE;

    @Column(name = "selection_reason", columnDefinition = "text")
    private String selectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (handoffPenaltyS == null) {
            handoffPenaltyS = 0;
        }
        if (selected == null) {
            selected = Boolean.FALSE;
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

    public GraphNode getGraphNode() {
        return graphNode;
    }

    public void setGraphNode(GraphNode graphNode) {
        this.graphNode = graphNode;
    }

    public BigDecimal getVehicleDistanceM() {
        return vehicleDistanceM;
    }

    public void setVehicleDistanceM(BigDecimal vehicleDistanceM) {
        this.vehicleDistanceM = vehicleDistanceM;
    }

    public Integer getVehicleTimeS() {
        return vehicleTimeS;
    }

    public void setVehicleTimeS(Integer vehicleTimeS) {
        this.vehicleTimeS = vehicleTimeS;
    }

    public Integer getHandoffPenaltyS() {
        return handoffPenaltyS;
    }

    public void setHandoffPenaltyS(Integer handoffPenaltyS) {
        this.handoffPenaltyS = handoffPenaltyS;
    }

    public BigDecimal getPedestrianDistanceM() {
        return pedestrianDistanceM;
    }

    public void setPedestrianDistanceM(BigDecimal pedestrianDistanceM) {
        this.pedestrianDistanceM = pedestrianDistanceM;
    }

    public Integer getPedestrianTimeS() {
        return pedestrianTimeS;
    }

    public void setPedestrianTimeS(Integer pedestrianTimeS) {
        this.pedestrianTimeS = pedestrianTimeS;
    }

    public Integer getTotalCostS() {
        return totalCostS;
    }

    public void setTotalCostS(Integer totalCostS) {
        this.totalCostS = totalCostS;
    }

    public Integer getCandidateRank() {
        return candidateRank;
    }

    public void setCandidateRank(Integer candidateRank) {
        this.candidateRank = candidateRank;
    }

    public Boolean getSelected() {
        return selected;
    }

    public void setSelected(Boolean selected) {
        this.selected = selected;
    }

    public String getSelectionReason() {
        return selectionReason;
    }

    public void setSelectionReason(String selectionReason) {
        this.selectionReason = selectionReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
