package com.emergencylastmile.response;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.sql.SQLException;
import java.sql.Savepoint;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * End-to-end PostgreSQL + PostGIS (extensions schema) + Flyway + Hibernate ddl-auto=validate integration tests.
 *
 * <p>The whole test runs inside one outer Spring test transaction (JpaTransactionManager) that is rolled back at the
 * end, so no fixture rows (including the temporary auth.users row) remain in the isolated test database. Flyway
 * migrations run at context startup on their own committed transactions and DO persist.
 *
 * <p>Negative constraint checks execute raw SQL through JdbcTemplate, which participates in the outer transaction via
 * the JDBC ConnectionHolder that JpaTransactionManager binds for the DataSource (the same physical connection that
 * Hibernate uses). Each check is wrapped in an explicit JDBC savepoint ({@link java.sql.Connection#setSavepoint()})
 * that is always rolled back and released, so a failed statement never leaves the outer transaction aborted.
 * Spring nested transactions (Propagation.NESTED) are deliberately NOT used: JpaTransactionManager with
 * HibernateJpaDialect does not support savepoints. Each check asserts the exact PostgreSQL SQLState.
 *
 * <p>Requires: RUN_POSTGRES_INTEGRATION_TESTS=true, DB_URL, DB_USERNAME, DB_PASSWORD.
 */
@SpringBootTest
@Tag("postgres-integration")
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_INTEGRATION_TESTS", matches = "true")
// Placeholder JWT settings so the application context starts: this test performs no JWT verification, and the JWKS
// URI is never contacted (keys are fetched lazily on the first token).
@TestPropertySource(properties = {
        "app.security.supabase.issuer-uri=https://integration-test.supabase.invalid/auth/v1",
        "app.security.supabase.jwks-uri=https://integration-test.supabase.invalid/auth/v1/.well-known/jwks.json",
        "app.security.supabase.expected-audience=authenticated"
})
class PostgresDatabaseIntegrationTest {

    /** PostgreSQL SQLStates asserted by negative constraint checks. */
    private static final String CHECK_VIOLATION = "23514";
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String RAISE_EXCEPTION = "P0001";

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
        admin.setFullName("Test Map Administrator");
        admin.setRole(UserRole.MAP_ADMINISTRATOR);
        admin = appUserRepository.saveAndFlush(admin);

        VehicleProfile ambulance = new VehicleProfile();
        ambulance.setName("Test Ambulance " + UUID.randomUUID());
        ambulance.setWidthMeters(new BigDecimal("2.10"));
        ambulance = vehicleProfileRepository.saveAndFlush(ambulance);

        int baseVersion = Math.abs(UUID.randomUUID().hashCode()) % 100000 + 1000;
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

        UUID v1Id = v1.getId();
        UUID v2Id = v2.getId();
        UUID adminId = admin.getUserId();
        UUID handoffNodeId = handoffNode.getId();
        UUID incidentNodeId = incidentNode.getId();
        UUID otherVersionNodeId = otherVersionNode.getId();

        // Handoff safety check: width >= 3.5 without VERIFIED + admin fails (V2 chk_graph_nodes_handoff_safety)
        assertSqlConstraintFailure("unsafe handoff node", CHECK_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO graph_nodes (graph_version_id, node_code, node_type, geom, is_handoff_allowed, verified_road_width_m) "
                        + "VALUES (?, 'N-UNSAFE', 'HANDOFF', extensions.ST_SetSRID(extensions.ST_MakePoint(72.8536, 19.0422), 4326), TRUE, 4.00)",
                v1Id));

        // Vehicle clearance check: vehicle_allowed = true without min_width_m fails (V2 chk_graph_edges_vehicle_clearance)
        assertSqlConstraintFailure("vehicle edge without min_width_m", CHECK_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO graph_edges (graph_version_id, edge_code, source_node_id, target_node_id, edge_type, geom, length_m, vehicle_allowed) "
                        + "VALUES (?, 'E-NO-MINWIDTH', ?, ?, 'INTERNAL_LANE', "
                        + "extensions.ST_SetSRID(extensions.ST_MakeLine(extensions.ST_MakePoint(72.8536, 19.0422), extensions.ST_MakePoint(72.8542, 19.0428)), 4326), "
                        + "50.00, TRUE)",
                v1Id, handoffNodeId, incidentNodeId));

        // Composite FK check: edge in v1 cannot reference node in v2 (V2 fk_graph_edges_target_node)
        assertSqlConstraintFailure("cross-version edge target node", FOREIGN_KEY_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO graph_edges (graph_version_id, edge_code, source_node_id, target_node_id, edge_type, geom, length_m) "
                        + "VALUES (?, 'E-BAD-VER', ?, ?, 'PEDESTRIAN_PASSAGE', "
                        + "extensions.ST_SetSRID(extensions.ST_MakeLine(extensions.ST_MakePoint(72.8536, 19.0422), extensions.ST_MakePoint(72.8542, 19.0428)), 4326), "
                        + "75.00)",
                v1Id, handoffNodeId, otherVersionNodeId));

        // Pedestrian edge with NULL width_m is allowed and directionality enum variants persist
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

        GraphEdge reverseEdge = new GraphEdge();
        reverseEdge.setGraphVersion(v1);
        reverseEdge.setEdgeCode("E-VEH-REV");
        reverseEdge.setSourceNode(incidentNode);
        reverseEdge.setTargetNode(handoffNode);
        reverseEdge.setEdgeType(EdgeType.MAIN_ROAD);
        reverseEdge.setGeom(edgeGeom);
        reverseEdge.setLengthM(new BigDecimal("75.00"));
        reverseEdge.setMinWidthM(new BigDecimal("3.80"));
        reverseEdge.setVehicleAllowed(true);
        reverseEdge.setDirectionality(Directionality.REVERSE_ONLY);
        reverseEdge.setStatus(EdgeStatus.OPEN);
        reverseEdge = graphEdgeRepository.saveAndFlush(reverseEdge);
        assertThat(reverseEdge.getId()).isNotNull();

        Landmark landmarkV1 = new Landmark();
        landmarkV1.setGraphVersion(v1);
        landmarkV1.setGraphNode(incidentNode);
        landmarkV1.setName("Test Landmark V1");
        landmarkV1.setLandmarkType(LandmarkType.WATER_TAP);
        landmarkV1.setGeom(p2);
        landmarkV1 = landmarkRepository.saveAndFlush(landmarkV1);

        Landmark landmarkV2 = new Landmark();
        landmarkV2.setGraphVersion(v2);
        landmarkV2.setGraphNode(otherVersionNode);
        landmarkV2.setName("Test Landmark V2");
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

        Incident secondIncident = new Incident();
        secondIncident.setReportedBy(admin);
        secondIncident.setReportedLocation(p1);
        secondIncident.setStatus(IncidentStatus.REPORTED);
        secondIncident = incidentRepository.saveAndFlush(secondIncident);

        UUID incidentId = incident.getId();
        UUID secondIncidentId = secondIncident.getId();
        UUID pedEdgeId = pedEdge.getId();
        UUID landmarkV2Id = landmarkV2.getId();

        // Node/edge exclusivity and edge fraction validation (V4 chk_glc_target_exclusivity_and_fraction)
        assertSqlConstraintFailure("edge connection with fraction > 1", CHECK_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO graph_location_connections (graph_version_id, incident_id, connection_target_type, access_mode, graph_edge_id, edge_fraction, snapped_location, snap_distance_m) "
                        + "VALUES (?, ?, 'EDGE', 'PEDESTRIAN', ?, 1.250000, extensions.ST_SetSRID(extensions.ST_MakePoint(72.8542, 19.0428), 4326), 4.20)",
                v1Id, incidentId, pedEdgeId));

        assertSqlConstraintFailure("NODE connection without graph_node_id", CHECK_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO graph_location_connections (graph_version_id, incident_id, connection_target_type, access_mode, snapped_location, snap_distance_m) "
                        + "VALUES (?, ?, 'NODE', 'VEHICLE', extensions.ST_SetSRID(extensions.ST_MakePoint(72.8536, 19.0422), 4326), 1.00)",
                v1Id, incidentId));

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

        UUID ambulanceId = ambulance.getId();
        UUID unconfirmedStartId = unconfirmedStart.getId();

        // Unconfirmed connection rejected by route plan trigger (V8 validate_route_plan_integrity RAISE EXCEPTION)
        assertSqlConstraintFailure("route plan with UNCONFIRMED start connection", RAISE_EXCEPTION, () -> jdbcTemplate.update(
                "INSERT INTO route_plans (incident_id, graph_version_id, vehicle_profile_id, vehicle_start_location, vehicle_start_connection_id) "
                        + "VALUES (?, ?, ?, extensions.ST_SetSRID(extensions.ST_MakePoint(72.8536, 19.0422), 4326), ?)",
                incidentId, v1Id, ambulanceId, unconfirmedStartId));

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

        // Verify deferred handoff-candidate agreement constraint passes on valid route
        jdbcTemplate.execute("SET CONSTRAINTS ALL IMMEDIATE");

        UUID routePlanId = routePlan.getId();

        // Only one selected candidate allowed per route plan (V8 partial unique index uq_route_handoff_one_selected)
        assertSqlConstraintFailure("second selected handoff candidate", UNIQUE_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO route_handoff_candidates (route_plan_id, graph_version_id, graph_node_id, vehicle_distance_m, vehicle_time_s, handoff_penalty_s, pedestrian_distance_m, pedestrian_time_s, total_cost_s, candidate_rank, is_selected) "
                        + "VALUES (?, ?, ?, 60.00, 20, 90, 50.00, 100, 210, 2, TRUE)",
                routePlanId, v1Id, incidentNodeId));

        // Segment cannot reference landmark from v2 (V5 fk_rps_landmark)
        assertSqlConstraintFailure("segment referencing v2 landmark", FOREIGN_KEY_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO route_plan_segments (route_plan_id, graph_version_id, sequence_no, segment_mode, graph_edge_id, geometry_snapshot, distance_m, estimated_time_s, landmark_id) "
                        + "VALUES (?, ?, 1, 'PEDESTRIAN', ?, "
                        + "extensions.ST_SetSRID(extensions.ST_MakeLine(extensions.ST_MakePoint(72.8536, 19.0422), extensions.ST_MakePoint(72.8542, 19.0428)), 4326), "
                        + "75.00, 187, ?)",
                routePlanId, v1Id, pedEdgeId, landmarkV2Id));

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

        // Duplicate segment sequence rejected (V5 uq_route_plan_segments_plan_seq)
        assertSqlConstraintFailure("duplicate segment sequence_no", UNIQUE_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO route_plan_segments (route_plan_id, graph_version_id, sequence_no, segment_mode, graph_edge_id, geometry_snapshot, distance_m, estimated_time_s) "
                        + "VALUES (?, ?, 1, 'PEDESTRIAN', ?, "
                        + "extensions.ST_SetSRID(extensions.ST_MakeLine(extensions.ST_MakePoint(72.8536, 19.0422), extensions.ST_MakePoint(72.8542, 19.0428)), 4326), "
                        + "75.00, 187)",
                routePlanId, v1Id, pedEdgeId));

        // Emergency response cannot link a route plan belonging to a different incident (V6 fk_emergency_responses_route_plan)
        assertSqlConstraintFailure("response linking another incident's route plan", FOREIGN_KEY_VIOLATION, () -> jdbcTemplate.update(
                "INSERT INTO emergency_responses (incident_id, active_route_plan_id) VALUES (?, ?)",
                secondIncidentId, routePlanId));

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
        report.setDescription("Test obstruction report");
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

        // Immutability check against ACTIVE graph version (publish v1 only if none active yet)
        Optional<GraphVersion> existingActive = graphVersionRepository.findByStatus(GraphVersionStatus.ACTIVE);
        UUID activeVersionId;
        if (existingActive.isEmpty()) {
            v1.setStatus(GraphVersionStatus.ACTIVE);
            v1.setPublishedBy(admin);
            v1.setPublishedAt(Instant.now());
            v1 = graphVersionRepository.saveAndFlush(v1);
            activeVersionId = v1.getId();
        } else {
            activeVersionId = existingActive.get().getId();
        }

        // V8 enforce_graph_version_immutability BEFORE INSERT trigger RAISE EXCEPTION
        assertSqlConstraintFailure("insert into ACTIVE graph version", RAISE_EXCEPTION, () -> jdbcTemplate.update(
                "INSERT INTO graph_nodes (graph_version_id, node_code, node_type, geom) "
                        + "VALUES (?, 'N-IMMUTABLE', 'JUNCTION', extensions.ST_SetSRID(extensions.ST_MakePoint(72.8536, 19.0422), 4326))",
                activeVersionId));

        // Verify RLS is enabled on all 14 public tables
        Integer rlsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                        + "WHERE n.nspname = 'public' AND c.relkind = 'r' AND c.relrowsecurity = TRUE "
                        + "AND c.relname IN ('app_users','vehicle_profiles','graph_versions','graph_nodes','graph_edges',"
                        + "'landmarks','incidents','graph_location_connections','route_plans','route_handoff_candidates',"
                        + "'route_plan_segments','emergency_responses','path_reports','report_evidence')",
                Integer.class);
        assertThat(rlsCount).isEqualTo(14);
        assertThat(adminId).isNotNull();
    }

    /**
     * Runs {@code action} (raw SQL via JdbcTemplate) inside an explicit JDBC savepoint on the transaction-bound
     * connection and asserts it fails with exactly {@code expectedSqlState}.
     *
     * <p>The savepoint is ALWAYS rolled back and released, whether the statement fails as expected, fails with an
     * unexpected SQLState, or unexpectedly succeeds, so the outer transaction stays usable and no row survives the
     * check. Savepoint cleanup happens before any assertion is evaluated; if cleanup itself fails, that failure is
     * thrown (with the statement's exception attached as suppressed) instead of being hidden.
     */
    private void assertSqlConstraintFailure(String check, String expectedSqlState, Runnable action) {
        DataSource dataSource = jdbcTemplate.getDataSource();
        assertThat(TransactionSynchronizationManager.isActualTransactionActive())
                .as("negative check '%s' must run inside the outer test transaction", check)
                .isTrue();
        assertThat(TransactionSynchronizationManager.getResource(dataSource))
                .as("negative check '%s': JpaTransactionManager must bind its JDBC connection for JdbcTemplate", check)
                .isInstanceOf(ConnectionHolder.class);

        // ConnectionCallback obtains the connection through DataSourceUtils, i.e. the ConnectionHolder bound by the
        // outer JPA transaction; JdbcTemplate hands us a close-suppressing proxy and only releases its reference.
        RuntimeException statementFailure = jdbcTemplate.execute((ConnectionCallback<RuntimeException>) connection -> {
            if (connection.getAutoCommit()) {
                throw new IllegalStateException(
                        "Negative check '" + check + "' requires a transactional connection, but autoCommit=true");
            }
            Savepoint savepoint = connection.setSavepoint();
            RuntimeException captured = null;
            try {
                // Nested JdbcTemplate call resolves to the same bound connection.
                action.run();
            } catch (RuntimeException ex) {
                captured = ex;
            }
            try {
                connection.rollback(savepoint);
                connection.releaseSavepoint(savepoint);
            } catch (SQLException cleanupFailure) {
                if (captured != null) {
                    cleanupFailure.addSuppressed(captured);
                }
                throw cleanupFailure;
            }
            return captured;
        });

        if (statementFailure == null) {
            throw new AssertionError(String.format(
                    "Negative check '%s' expected SQLState %s, but the statement succeeded "
                            + "(the inserted row was rolled back to the savepoint)",
                    check, expectedSqlState));
        }

        List<String> sqlStates = collectSqlStates(statementFailure);
        String actualSqlState = sqlStates.isEmpty() ? null : sqlStates.get(0);
        if (!expectedSqlState.equals(actualSqlState)) {
            throw new AssertionError(String.format(
                    "Negative check '%s' expected SQLState %s but got %s (all SQLStates in chain: %s). "
                            + "Original exception: %s",
                    check, expectedSqlState, actualSqlState, sqlStates, statementFailure), statementFailure);
        }
    }

    /**
     * Collects SQLStates in order from the exception cause chain, including each SQLException's
     * {@link SQLException#getNextException() next-exception} chain. The first entry is the primary database error.
     */
    private static List<String> collectSqlStates(Throwable failure) {
        List<String> states = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable current = failure; current != null && seen.add(current); current = current.getCause()) {
            if (current instanceof SQLException sqlException) {
                for (SQLException next = sqlException; next != null; next = next.getNextException()) {
                    if (next != sqlException && !seen.add(next)) {
                        break;
                    }
                    if (next.getSQLState() != null) {
                        states.add(next.getSQLState());
                    }
                }
            }
        }
        return states;
    }
}
