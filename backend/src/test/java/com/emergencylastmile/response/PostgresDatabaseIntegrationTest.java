package com.emergencylastmile.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.common.entity.VerificationStatus;
import com.emergencylastmile.common.repository.AppUserRepository;
import com.emergencylastmile.graph.entity.Directionality;
import com.emergencylastmile.graph.entity.EdgeStatus;
import com.emergencylastmile.graph.entity.EdgeType;
import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphNodeType;
import com.emergencylastmile.graph.entity.GraphVersion;
import com.emergencylastmile.graph.entity.GraphVersionStatus;
import com.emergencylastmile.graph.repository.GraphEdgeRepository;
import com.emergencylastmile.graph.repository.GraphNodeRepository;
import com.emergencylastmile.graph.repository.GraphVersionRepository;
import com.emergencylastmile.handoff.entity.RouteHandoffCandidate;
import com.emergencylastmile.handoff.entity.RoutePlan;
import com.emergencylastmile.handoff.entity.RoutePlanSegment;
import com.emergencylastmile.handoff.entity.RoutePlanStatus;
import com.emergencylastmile.handoff.entity.RouteSegmentMode;
import com.emergencylastmile.handoff.model.HandoffDelayModel;
import com.emergencylastmile.handoff.repository.RouteHandoffCandidateRepository;
import com.emergencylastmile.handoff.repository.RoutePlanRepository;
import com.emergencylastmile.handoff.repository.RoutePlanSegmentRepository;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.incident.entity.IncidentStatus;
import com.emergencylastmile.incident.repository.IncidentRepository;
import com.emergencylastmile.landmark.entity.Landmark;
import com.emergencylastmile.landmark.entity.LandmarkType;
import com.emergencylastmile.landmark.repository.LandmarkRepository;
import com.emergencylastmile.localization.entity.AccessMode;
import com.emergencylastmile.localization.entity.ConfirmationStatus;
import com.emergencylastmile.localization.entity.ConnectionTargetType;
import com.emergencylastmile.localization.entity.GraphLocationConnection;
import com.emergencylastmile.localization.repository.GraphLocationConnectionRepository;
import com.emergencylastmile.reports.entity.PathReport;
import com.emergencylastmile.reports.entity.PathReportStatus;
import com.emergencylastmile.reports.entity.PathReportType;
import com.emergencylastmile.reports.entity.ReportEvidence;
import com.emergencylastmile.reports.repository.PathReportRepository;
import com.emergencylastmile.reports.repository.ReportEvidenceRepository;
import com.emergencylastmile.response.entity.EmergencyResponse;
import com.emergencylastmile.response.entity.EmergencyResponseStatus;
import com.emergencylastmile.response.repository.EmergencyResponseRepository;
import com.emergencylastmile.vehicle.entity.VehicleProfile;
import com.emergencylastmile.vehicle.repository.VehicleProfileRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * End-to-end PostgreSQL + PostGIS (extensions schema) + Flyway + Hibernate ddl-auto=validate integration tests.
 * Runs inside an outer rolled-back transaction using SAVEPOINTs (Propagation.NESTED) for negative constraint checks
 * so the target database is never polluted with test rows.
 * Requires: RUN_POSTGRES_INTEGRATION_TESTS=true, DB_URL, DB_USERNAME, DB_PASSWORD.
 */
@SpringBootTest
@Tag("postgres-integration")
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_INTEGRATION_TESTS", matches = "true")
class PostgresDatabaseIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private GeometryFactory geometryFactory;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private VehicleProfileRepository vehicleProfileRepository;

    @Autowired
    private GraphVersionRepository graphVersionRepository;

    @Autowired
    private GraphNodeRepository graphNodeRepository;

    @Autowired
    private GraphEdgeRepository graphEdgeRepository;

    @Autowired
    private LandmarkRepository landmarkRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private GraphLocationConnectionRepository connectionRepository;

    @Autowired
    private RoutePlanRepository routePlanRepository;

    @Autowired
    private RouteHandoffCandidateRepository candidateRepository;

    @Autowired
    private RoutePlanSegmentRepository segmentRepository;

    @Autowired
    private EmergencyResponseRepository responseRepository;

    @Autowired
    private PathReportRepository pathReportRepository;

    @Autowired
    private ReportEvidenceRepository evidenceRepository;

    @Test
    void persistsAllEntitiesEnforcesConstraintsAndRollsBackCleanly() {
        UUID adminAuthId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO auth.users (id) VALUES (?)", adminAuthId);

        AppUser admin = new AppUser();
        admin.setUserId(adminAuthId);
        admin.setFullName("Dharavi Map Administrator");
        admin.setRole(UserRole.MAP_ADMINISTRATOR);
        admin = appUserRepository.saveAndFlush(admin);

        VehicleProfile ambulance = new VehicleProfile();
        ambulance.setName("Standard Ambulance " + UUID.randomUUID());
        ambulance.setWidthMeters(new BigDecimal("2.10"));
        ambulance = vehicleProfileRepository.saveAndFlush(ambulance);

        int baseVersion = Math.abs(UUID.randomUUID().hashCode()) % 100000 + 100;
        GraphVersion v1 = new GraphVersion();
        v1.setVersionNumber(baseVersion);
        v1.setStatus(GraphVersionStatus.DRAFT);
        v1.setCreatedBy(admin);
        v1 = graphVersionRepository.saveAndFlush(v1);

        GraphVersion v2 = new GraphVersion();
        v2.setVersionNumber(baseVersion + 1);
        v2.setStatus(GraphVersionStatus.DRAFT);
        v2.setCreatedBy(admin);
        v2 = graphVersionRepository.saveAndFlush(v2);

        Point p1 = geometryFactory.createPoint(new Coordinate(72.8536, 19.0422));
        Point p2 = geometryFactory.createPoint(new Coordinate(72.8542, 19.0428));
        LineString edgeGeom = geometryFactory.createLineString(new Coordinate[]{p1.getCoordinate(), p2.getCoordinate()});

        // Metric PostGIS distance calculation using geography cast (never lat/lon subtraction)
        Double distanceMeters = jdbcTemplate.queryForObject(
                "SELECT extensions.ST_Distance(extensions.ST_SetSRID(extensions.ST_MakePoint(72.8536, 19.0422), 4326)::extensions.geography, "
                        + "extensions.ST_SetSRID(extensions.ST_MakePoint(72.8542, 19.0428), 4326)::extensions.geography)",
                Double.class);
        assertThat(distanceMeters).isNotNull().isBetween(80.0, 105.0);

        GraphNode handoffNode = new GraphNode();
        handoffNode.setGraphVersion(v1);
        handoffNode.setNodeCode("N-HANDOFF-1");
        handoffNode.setNodeType(GraphNodeType.HANDOFF);
        handoffNode.setGeom(p1);
        handoffNode.setHandoffAllowed(true);
        handoffNode.setHandoffVerificationStatus(VerificationStatus.VERIFIED);
        handoffNode.setHandoffVerifiedBy(admin);
        handoffNode.setHandoffVerifiedAt(Instant.now());
        handoffNode.setVerifiedRoadWidthM(new BigDecimal("4.00"));
        handoffNode.setHighCongestion(true);
        handoffNode = graphNodeRepository.saveAndFlush(handoffNode);

        GraphNode incidentNode = new GraphNode();
        incidentNode.setGraphVersion(v1);
        incidentNode.setNodeCode("N-PED-1");
        incidentNode.setNodeType(GraphNodeType.JUNCTION);
        incidentNode.setGeom(p2);
        incidentNode = graphNodeRepository.saveAndFlush(incidentNode);

        GraphNode otherVersionNode = new GraphNode();
        otherVersionNode.setGraphVersion(v2);
        otherVersionNode.setNodeCode("N-OTHER-V2");
        otherVersionNode.setNodeType(GraphNodeType.JUNCTION);
        otherVersionNode.setGeom(p2);
        otherVersionNode = graphNodeRepository.saveAndFlush(otherVersionNode);

        // Handoff safety check: width >= 3.5 without VERIFIED + admin fails
        GraphNode unsafeHandoff = new GraphNode();
        unsafeHandoff.setGraphVersion(v1);
        unsafeHandoff.setNodeCode("N-UNSAFE");
        unsafeHandoff.setNodeType(GraphNodeType.HANDOFF);
        unsafeHandoff.setGeom(p1);
        unsafeHandoff.setHandoffAllowed(true);
        unsafeHandoff.setVerifiedRoadWidthM(new BigDecimal("4.00"));
        assertConstraintFailure(() -> graphNodeRepository.saveAndFlush(unsafeHandoff));

        // Vehicle clearance check: vehicle_allowed = true without min_width_m fails
        GraphEdge unknownVehicleClearance = new GraphEdge();
        unknownVehicleClearance.setGraphVersion(v1);
        unknownVehicleClearance.setEdgeCode("E-NO-MINWIDTH");
        unknownVehicleClearance.setSourceNode(handoffNode);
        unknownVehicleClearance.setTargetNode(incidentNode);
        unknownVehicleClearance.setEdgeType(EdgeType.INTERNAL_LANE);
        unknownVehicleClearance.setGeom(edgeGeom);
        unknownVehicleClearance.setLengthM(new BigDecimal("50.00"));
        unknownVehicleClearance.setVehicleAllowed(true);
        assertConstraintFailure(() -> graphEdgeRepository.saveAndFlush(unknownVehicleClearance));

        // Composite FK check: edge in v1 cannot reference node in v2
        GraphEdge crossVersionEdge = new GraphEdge();
        crossVersionEdge.setGraphVersion(v1);
        crossVersionEdge.setEdgeCode("E-BAD");
        crossVersionEdge.setSourceNode(handoffNode);
        crossVersionEdge.setTargetNode(otherVersionNode);
        crossVersionEdge.setEdgeType(EdgeType.PEDESTRIAN_PASSAGE);
        crossVersionEdge.setGeom(edgeGeom);
        crossVersionEdge.setLengthM(new BigDecimal("75.00"));
        assertConstraintFailure(() -> graphEdgeRepository.saveAndFlush(crossVersionEdge));

        // Pedestrian edge with NULL width_m is allowed
        GraphEdge pedEdge = new GraphEdge();
        pedEdge.setGraphVersion(v1);
        pedEdge.setEdgeCode("E-PED-1");
        pedEdge.setSourceNode(handoffNode);
        pedEdge.setTargetNode(incidentNode);
        pedEdge.setEdgeType(EdgeType.PEDESTRIAN_PASSAGE);
        pedEdge.setGeom(edgeGeom);
        pedEdge.setLengthM(new BigDecimal("75.00"));
        pedEdge.setWidthM(null);
        pedEdge.setHasSteps(true);
        pedEdge.setDirectionality(Directionality.FORWARD_ONLY);
        pedEdge.setStatus(EdgeStatus.OPEN);
        pedEdge = graphEdgeRepository.saveAndFlush(pedEdge);

        Landmark landmarkV1 = new Landmark();
        landmarkV1.setGraphVersion(v1);
        landmarkV1.setGraphNode(incidentNode);
        landmarkV1.setName("Community Water Tap");
        landmarkV1.setLandmarkType(LandmarkType.WATER_TAP);
        landmarkV1.setGeom(p2);
        landmarkV1 = landmarkRepository.saveAndFlush(landmarkV1);

        Landmark landmarkV2 = new Landmark();
        landmarkV2.setGraphVersion(v2);
        landmarkV2.setGraphNode(otherVersionNode);
        landmarkV2.setName("V2 Landmark");
        landmarkV2.setLandmarkType(LandmarkType.CLINIC);
        landmarkV2.setGeom(p2);
        landmarkV2 = landmarkRepository.saveAndFlush(landmarkV2);

        Incident incident = new Incident();
        incident.setReportedBy(admin);
        incident.setReportedLocation(p2);
        incident.setNearestLandmark(landmarkV1);
        incident.setStatus(IncidentStatus.LOCALIZED);
        incident.setPinConfirmed(true);
        incident.setPinConfirmedBy(admin);
        incident.setPinConfirmedAt(Instant.now());
        incident = incidentRepository.saveAndFlush(incident);

        // Node/edge exclusivity and edge fraction validation
        GraphLocationConnection badFraction = new GraphLocationConnection();
        badFraction.setGraphVersion(v1);
        badFraction.setIncident(incident);
        badFraction.setConnectionTargetType(ConnectionTargetType.EDGE);
        badFraction.setAccessMode(AccessMode.PEDESTRIAN);
        badFraction.setGraphEdge(pedEdge);
        badFraction.setEdgeFraction(new BigDecimal("1.250000"));
        badFraction.setSnappedLocation(p2);
        badFraction.setSnapDistanceM(new BigDecimal("4.20"));
        assertConstraintFailure(() -> connectionRepository.saveAndFlush(badFraction));

        GraphLocationConnection bothNull = new GraphLocationConnection();
        bothNull.setGraphVersion(v1);
        bothNull.setIncident(incident);
        bothNull.setConnectionTargetType(ConnectionTargetType.NODE);
        bothNull.setAccessMode(AccessMode.VEHICLE);
        bothNull.setSnappedLocation(p1);
        bothNull.setSnapDistanceM(new BigDecimal("1.00"));
        assertConstraintFailure(() -> connectionRepository.saveAndFlush(bothNull));

        GraphLocationConnection unconfirmedStart = new GraphLocationConnection();
        unconfirmedStart.setGraphVersion(v1);
        unconfirmedStart.setIncident(incident);
        unconfirmedStart.setConnectionTargetType(ConnectionTargetType.NODE);
        unconfirmedStart.setAccessMode(AccessMode.VEHICLE);
        unconfirmedStart.setGraphNode(handoffNode);
        unconfirmedStart.setSnappedLocation(p1);
        unconfirmedStart.setSnapDistanceM(new BigDecimal("2.50"));
        unconfirmedStart.setConfirmationStatus(ConfirmationStatus.UNCONFIRMED);
        unconfirmedStart = connectionRepository.saveAndFlush(unconfirmedStart);

        GraphLocationConnection confirmedStart = new GraphLocationConnection();
        confirmedStart.setGraphVersion(v1);
        confirmedStart.setIncident(incident);
        confirmedStart.setConnectionTargetType(ConnectionTargetType.NODE);
        confirmedStart.setAccessMode(AccessMode.VEHICLE);
        confirmedStart.setGraphNode(handoffNode);
        confirmedStart.setSnappedLocation(p1);
        confirmedStart.setSnapDistanceM(new BigDecimal("2.50"));
        confirmedStart.setConfirmationStatus(ConfirmationStatus.CONFIRMED);
        confirmedStart.setConfirmedBy(admin);
        confirmedStart.setConfirmedAt(Instant.now());
        confirmedStart = connectionRepository.saveAndFlush(confirmedStart);

        GraphLocationConnection confirmedIncidentConn = new GraphLocationConnection();
        confirmedIncidentConn.setGraphVersion(v1);
        confirmedIncidentConn.setIncident(incident);
        confirmedIncidentConn.setConnectionTargetType(ConnectionTargetType.EDGE);
        confirmedIncidentConn.setAccessMode(AccessMode.PEDESTRIAN);
        confirmedIncidentConn.setGraphEdge(pedEdge);
        confirmedIncidentConn.setEdgeFraction(new BigDecimal("0.500000"));
        confirmedIncidentConn.setSnappedLocation(p2);
        confirmedIncidentConn.setSnapDistanceM(new BigDecimal("1.50"));
        confirmedIncidentConn.setConfirmationStatus(ConfirmationStatus.CONFIRMED);
        confirmedIncidentConn.setConfirmedBy(admin);
        confirmedIncidentConn.setConfirmedAt(Instant.now());
        confirmedIncidentConn = connectionRepository.saveAndFlush(confirmedIncidentConn);

        // Unconfirmed connection rejected by route plan trigger
        RoutePlan unconfirmedConnPlan = new RoutePlan();
        unconfirmedConnPlan.setIncident(incident);
        unconfirmedConnPlan.setGraphVersion(v1);
        unconfirmedConnPlan.setVehicleProfile(ambulance);
        unconfirmedConnPlan.setVehicleStartLocation(p1);
        unconfirmedConnPlan.setVehicleStartConnection(unconfirmedStart);
        assertConstraintFailure(() -> routePlanRepository.saveAndFlush(unconfirmedConnPlan));

        // CALCULATED route without external city approach succeeds when internal totals match
        int handoffSeconds = HandoffDelayModel.calculateHandoffDelaySeconds(handoffNode.getHighCongestion());
        RoutePlan routePlan = new RoutePlan();
        routePlan.setIncident(incident);
        routePlan.setGraphVersion(v1);
        routePlan.setVehicleProfile(ambulance);
        routePlan.setPlannedBy(admin);
        routePlan.setVehicleStartLocation(p1);
        routePlan.setVehicleStartConnection(confirmedStart);
        routePlan.setIncidentConnection(confirmedIncidentConn);
        routePlan.setSelectedHandoffNode(handoffNode);
        routePlan.setRouteStatus(RoutePlanStatus.PENDING);
        routePlan = routePlanRepository.saveAndFlush(routePlan);

        RouteHandoffCandidate cand1 = new RouteHandoffCandidate();
        cand1.setRoutePlan(routePlan);
        cand1.setGraphVersion(v1);
        cand1.setGraphNode(handoffNode);
        cand1.setVehicleDistanceM(new BigDecimal("50.00"));
        cand1.setVehicleTimeS(15);
        cand1.setHandoffPenaltyS(handoffSeconds);
        cand1.setPedestrianDistanceM(new BigDecimal("75.00"));
        cand1.setPedestrianTimeS(187);
        cand1.setTotalCostS(15 + handoffSeconds + 187);
        cand1.setCandidateRank(1);
        cand1.setSelected(true);
        candidateRepository.saveAndFlush(cand1);

        routePlan.setSettlementVehicleDistanceM(new BigDecimal("50.00"));
        routePlan.setSettlementVehicleTimeS(15);
        routePlan.setHandoffTimeS(handoffSeconds);
        routePlan.setPedestrianDistanceM(new BigDecimal("75.00"));
        routePlan.setPedestrianTimeS(187);
        routePlan.setSettlementTotalDistanceM(new BigDecimal("125.00"));
        routePlan.setSettlementTotalTimeS(15 + handoffSeconds + 187);
        routePlan.setRouteStatus(RoutePlanStatus.CALCULATED);
        routePlan.setCalculatedAt(Instant.now());
        routePlan = routePlanRepository.saveAndFlush(routePlan);

        // Segment cannot reference landmark from v2
        RoutePlanSegment crossVersionLandmarkSeg = new RoutePlanSegment();
        crossVersionLandmarkSeg.setRoutePlan(routePlan);
        crossVersionLandmarkSeg.setGraphVersion(v1);
        crossVersionLandmarkSeg.setSequenceNo(1);
        crossVersionLandmarkSeg.setSegmentMode(RouteSegmentMode.PEDESTRIAN);
        crossVersionLandmarkSeg.setGraphEdge(pedEdge);
        crossVersionLandmarkSeg.setGeometrySnapshot(edgeGeom);
        crossVersionLandmarkSeg.setDistanceM(new BigDecimal("75.00"));
        crossVersionLandmarkSeg.setEstimatedTimeS(187);
        crossVersionLandmarkSeg.setLandmark(landmarkV2);
        assertConstraintFailure(() -> segmentRepository.saveAndFlush(crossVersionLandmarkSeg));

        RoutePlanSegment seg1 = new RoutePlanSegment();
        seg1.setRoutePlan(routePlan);
        seg1.setGraphVersion(v1);
        seg1.setSequenceNo(1);
        seg1.setSegmentMode(RouteSegmentMode.PEDESTRIAN);
        seg1.setGraphEdge(pedEdge);
        seg1.setFromNode(handoffNode);
        seg1.setToNode(incidentNode);
        seg1.setGeometrySnapshot(edgeGeom);
        seg1.setDistanceM(new BigDecimal("75.00"));
        seg1.setEstimatedTimeS(187);
        seg1.setLandmark(landmarkV1);
        segmentRepository.saveAndFlush(seg1);

        EmergencyResponse response = new EmergencyResponse();
        response.setIncident(incident);
        response.setActiveRoutePlan(routePlan);
        response.setVehicleProfile(ambulance);
        response.setAmbulanceDriver(admin);
        response.setMedicalResponder(admin);
        response.setStatus(EmergencyResponseStatus.ASSIGNED);
        response = responseRepository.saveAndFlush(response);
        assertThat(response.getId()).isNotNull();

        PathReport report = new PathReport();
        report.setReportedBy(admin);
        report.setGraphVersion(v1);
        report.setGraphEdge(pedEdge);
        report.setReportType(PathReportType.BLOCKED_PATH);
        report.setDescription("Temporary scaffolding blocking lane");
        report.setReportedLocation(p2);
        report.setStatus(PathReportStatus.PENDING);
        report = pathReportRepository.saveAndFlush(report);

        ReportEvidence evidence = new ReportEvidence();
        evidence.setPathReport(report);
        evidence.setUploadedBy(admin);
        evidence.setStoragePath("reports/" + report.getId() + "/photo.jpg");
        evidence.setMimeType("image/jpeg");
        evidence.setFileSizeBytes(204800L);
        evidence = evidenceRepository.saveAndFlush(evidence);
        assertThat(evidence.getId()).isNotNull();

        // Immutability check after publishing v1
        v1.setStatus(GraphVersionStatus.ACTIVE);
        v1.setPublishedBy(admin);
        v1.setPublishedAt(Instant.now());
        graphVersionRepository.saveAndFlush(v1);

        GraphNode blockedInsertOnActive = new GraphNode();
        blockedInsertOnActive.setGraphVersion(v1);
        blockedInsertOnActive.setNodeCode("N-IMMUTABLE");
        blockedInsertOnActive.setNodeType(GraphNodeType.JUNCTION);
        blockedInsertOnActive.setGeom(p1);
        assertConstraintFailure(() -> graphNodeRepository.saveAndFlush(blockedInsertOnActive));
    }

    private void assertConstraintFailure(Runnable action) {
        TransactionTemplate nested = new TransactionTemplate(transactionManager);
        nested.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        assertThatThrownBy(() -> nested.executeWithoutResult(status -> action.run()))
                .isInstanceOf(DataAccessException.class);
    }
}
