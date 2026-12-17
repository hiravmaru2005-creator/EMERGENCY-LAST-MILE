package com.emergencylastmile.handoff.entity;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.localization.entity.GraphLocationConnection;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "route_plans")
public class RoutePlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "graph_version_id", nullable = false)
    private GraphVersion graphVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_profile_id", nullable = false)
    private VehicleProfile vehicleProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "planned_by")
    private AppUser plannedBy;

    @Column(name = "vehicle_start_location", nullable = false, columnDefinition = "extensions.geometry(Point,4326)")
    private Point vehicleStartLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_start_connection_id")
    private GraphLocationConnection vehicleStartConnection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_connection_id")
    private GraphLocationConnection incidentConnection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selected_handoff_node_id")
    private GraphNode selectedHandoffNode;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "route_status", nullable = false, columnDefinition = "route_plan_status")
    private RoutePlanStatus routeStatus = RoutePlanStatus.PENDING;

    @Column(name = "city_approach_provider", length = 80)
    private String cityApproachProvider;

    @Column(name = "city_approach_geometry", columnDefinition = "extensions.geometry(LineString,4326)")
    private LineString cityApproachGeometry;

    @Column(name = "city_approach_distance_m", precision = 10, scale = 2)
    private BigDecimal cityApproachDistanceM;

    @Column(name = "city_approach_time_s")
    private Integer cityApproachTimeS;

    @Column(name = "settlement_vehicle_distance_m", precision = 10, scale = 2)
    private BigDecimal settlementVehicleDistanceM;

    @Column(name = "settlement_vehicle_time_s")
    private Integer settlementVehicleTimeS;

    @Column(name = "handoff_time_s")
    private Integer handoffTimeS;

    @Column(name = "pedestrian_distance_m", precision = 10, scale = 2)
    private BigDecimal pedestrianDistanceM;

    @Column(name = "pedestrian_time_s")
    private Integer pedestrianTimeS;

    @Column(name = "settlement_total_distance_m", precision = 10, scale = 2)
    private BigDecimal settlementTotalDistanceM;

    @Column(name = "settlement_total_time_s")
    private Integer settlementTotalTimeS;

    @Column(name = "end_to_end_distance_m", precision = 10, scale = 2)
    private BigDecimal endToEndDistanceM;

    @Column(name = "end_to_end_time_s")
    private Integer endToEndTimeS;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(name = "calculated_at")
    private Instant calculatedAt;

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
        if (routeStatus == null) {
            routeStatus = RoutePlanStatus.PENDING;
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

    public GraphVersion getGraphVersion() {
        return graphVersion;
    }

    public void setGraphVersion(GraphVersion graphVersion) {
        this.graphVersion = graphVersion;
    }

    public VehicleProfile getVehicleProfile() {
        return vehicleProfile;
    }

    public void setVehicleProfile(VehicleProfile vehicleProfile) {
        this.vehicleProfile = vehicleProfile;
    }

    public AppUser getPlannedBy() {
        return plannedBy;
    }

    public void setPlannedBy(AppUser plannedBy) {
        this.plannedBy = plannedBy;
    }

    public Point getVehicleStartLocation() {
        return vehicleStartLocation;
    }

    public void setVehicleStartLocation(Point vehicleStartLocation) {
        this.vehicleStartLocation = vehicleStartLocation;
    }

    public GraphLocationConnection getVehicleStartConnection() {
        return vehicleStartConnection;
    }

    public void setVehicleStartConnection(GraphLocationConnection vehicleStartConnection) {
        this.vehicleStartConnection = vehicleStartConnection;
    }

    public GraphLocationConnection getIncidentConnection() {
        return incidentConnection;
    }

    public void setIncidentConnection(GraphLocationConnection incidentConnection) {
        this.incidentConnection = incidentConnection;
    }

    public GraphNode getSelectedHandoffNode() {
        return selectedHandoffNode;
    }

    public void setSelectedHandoffNode(GraphNode selectedHandoffNode) {
        this.selectedHandoffNode = selectedHandoffNode;
    }

    public RoutePlanStatus getRouteStatus() {
        return routeStatus;
    }

    public void setRouteStatus(RoutePlanStatus routeStatus) {
        this.routeStatus = routeStatus;
    }

    public String getCityApproachProvider() {
        return cityApproachProvider;
    }

    public void setCityApproachProvider(String cityApproachProvider) {
        this.cityApproachProvider = cityApproachProvider;
    }

    public LineString getCityApproachGeometry() {
        return cityApproachGeometry;
    }

    public void setCityApproachGeometry(LineString cityApproachGeometry) {
        this.cityApproachGeometry = cityApproachGeometry;
    }

    public BigDecimal getCityApproachDistanceM() {
        return cityApproachDistanceM;
    }

    public void setCityApproachDistanceM(BigDecimal cityApproachDistanceM) {
        this.cityApproachDistanceM = cityApproachDistanceM;
    }

    public Integer getCityApproachTimeS() {
        return cityApproachTimeS;
    }

    public void setCityApproachTimeS(Integer cityApproachTimeS) {
        this.cityApproachTimeS = cityApproachTimeS;
    }

    public BigDecimal getSettlementVehicleDistanceM() {
        return settlementVehicleDistanceM;
    }

    public void setSettlementVehicleDistanceM(BigDecimal settlementVehicleDistanceM) {
        this.settlementVehicleDistanceM = settlementVehicleDistanceM;
    }

    public Integer getSettlementVehicleTimeS() {
        return settlementVehicleTimeS;
    }

    public void setSettlementVehicleTimeS(Integer settlementVehicleTimeS) {
        this.settlementVehicleTimeS = settlementVehicleTimeS;
    }

    public Integer getHandoffTimeS() {
        return handoffTimeS;
    }

    public void setHandoffTimeS(Integer handoffTimeS) {
        this.handoffTimeS = handoffTimeS;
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

    public BigDecimal getSettlementTotalDistanceM() {
        return settlementTotalDistanceM;
    }

    public void setSettlementTotalDistanceM(BigDecimal settlementTotalDistanceM) {
        this.settlementTotalDistanceM = settlementTotalDistanceM;
    }

    public Integer getSettlementTotalTimeS() {
        return settlementTotalTimeS;
    }

    public void setSettlementTotalTimeS(Integer settlementTotalTimeS) {
        this.settlementTotalTimeS = settlementTotalTimeS;
    }

    public BigDecimal getEndToEndDistanceM() {
        return endToEndDistanceM;
    }

    public void setEndToEndDistanceM(BigDecimal endToEndDistanceM) {
        this.endToEndDistanceM = endToEndDistanceM;
    }

    public Integer getEndToEndTimeS() {
        return endToEndTimeS;
    }

    public void setEndToEndTimeS(Integer endToEndTimeS) {
        this.endToEndTimeS = endToEndTimeS;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }

    public void setCalculatedAt(Instant calculatedAt) {
        this.calculatedAt = calculatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
