package com.emergencylastmile.graph;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class SchemaMigrationSqlVerificationTest {

    private static final List<String> MIGRATION_FILES = List.of(
            "db/migration/V1__create_enums_and_identity.sql",
            "db/migration/V2__create_graph_core.sql",
            "db/migration/V3__create_landmarks_and_incidents.sql",
            "db/migration/V4__create_graph_localization.sql",
            "db/migration/V5__create_routing_tables.sql",
            "db/migration/V6__create_emergency_responses.sql",
            "db/migration/V7__create_reports_and_evidence.sql",
            "db/migration/V8__create_indexes_and_integrity_rules.sql"
    );

    private static final List<String> ALL_TABLES = List.of(
            "app_users",
            "vehicle_profiles",
            "graph_versions",
            "graph_nodes",
            "graph_edges",
            "landmarks",
            "incidents",
            "graph_location_connections",
            "route_plans",
            "route_handoff_candidates",
            "route_plan_segments",
            "emergency_responses",
            "path_reports",
            "report_evidence"
    );

    @Test
    void allEightFlywayMigrationsExistAndContainExpectedTables() throws IOException {
        StringBuilder allSql = new StringBuilder();
        for (String path : MIGRATION_FILES) {
            ClassPathResource resource = new ClassPathResource(path);
            assertThat(resource.exists()).as("Migration exists: %s", path).isTrue();
            allSql.append(resource.getContentAsString(StandardCharsets.UTF_8)).append('\n');
        }

        String combined = allSql.toString();
        for (String table : ALL_TABLES) {
            assertThat(combined).contains("CREATE TABLE " + table + " ");
        }
    }

    @Test
    void v1EnforcesPostgisExtensionsSchemaStandardizedEnumsAndAuthUsersFk() throws IOException {
        String v1 = readMigration("db/migration/V1__create_enums_and_identity.sql");

        assertThat(v1).contains("WHERE e.extname = 'postgis'");
        assertThat(v1).contains("v_postgis_schema <> 'extensions'");
        assertThat(v1).doesNotContain("CREATE EXTENSION");
        assertThat(v1).contains("REFERENCES auth.users (id) ON DELETE CASCADE");

        // Standardized directionality & user_role enums
        assertThat(v1).contains("'BIDIRECTIONAL'");
        assertThat(v1).contains("'FORWARD_ONLY'");
        assertThat(v1).contains("'REVERSE_ONLY'");
        assertThat(v1).doesNotContain("ONE_WAY_FORWARD");
        assertThat(v1).doesNotContain("ONE_WAY_REVERSE");

        assertThat(v1).contains("'COMMUNITY_MEMBER'");
        assertThat(v1).contains("'MAP_ADMINISTRATOR'");

        // Unambiguous vehicle width & default internal speed 5.50 m/s
        assertThat(v1).contains("width_meters");
        assertThat(v1).contains("default_speed_mps");
        assertThat(v1).doesNotContain("minimum_clear_width_m");
    }

    @Test
    void graphCoreAndIncidentsEnforceVehicleClearanceHandoffCongestionAndPinConfirmation() throws IOException {
        String v2 = readMigration("db/migration/V2__create_graph_core.sql");
        String v3 = readMigration("db/migration/V3__create_landmarks_and_incidents.sql");

        // GraphNode: high_congestion, no redundant node reachability flags or handoff_penalty_seconds
        assertThat(v2).contains("high_congestion");
        assertThat(v2).doesNotContain("handoff_penalty_seconds");
        assertThat(v2).doesNotContain("is_vehicle_accessible");
        assertThat(v2).doesNotContain("is_pedestrian_accessible");
        assertThat(v2).contains("CONSTRAINT chk_graph_nodes_handoff_safety");
        assertThat(v2).contains("verified_road_width_m >= 3.50");
        assertThat(v2).contains("has_verified_junction_shoulder = TRUE");

        // GraphEdge: separated min_width_m and width_m, standardized field names, geometry validity
        assertThat(v2).contains("min_width_m");
        assertThat(v2).contains("width_m");
        assertThat(v2).contains("has_steps");
        assertThat(v2).contains("vehicle_allowed");
        assertThat(v2).contains("pedestrian_allowed");
        assertThat(v2).doesNotContain("has_stairs");
        assertThat(v2).contains("CONSTRAINT chk_graph_edges_vehicle_clearance");
        assertThat(v2).contains("CHECK (vehicle_allowed = FALSE OR min_width_m IS NOT NULL)");
        assertThat(v2).contains("extensions.ST_IsValid(geom)");
        assertThat(v2).contains("extensions.ST_NumPoints(geom) >= 2");
        assertThat(v2).contains("extensions.ST_SRID(geom) = 4326");

        // Incidents: authenticated reported_by and pin_confirmed_by requirement
        assertThat(v3).contains("reported_by          UUID NOT NULL REFERENCES app_users (user_id)");
        assertThat(v3).contains("pin_confirmed_by IS NOT NULL AND pin_confirmed_at IS NOT NULL");
    }

    @Test
    void routingLocalizationAndResponsesEnforceCrossTableIntegrityAndArithmetic() throws IOException {
        String v4 = readMigration("db/migration/V4__create_graph_localization.sql");
        String v5 = readMigration("db/migration/V5__create_routing_tables.sql");
        String v6 = readMigration("db/migration/V6__create_emergency_responses.sql");
        String v7 = readMigration("db/migration/V7__create_reports_and_evidence.sql");

        assertThat(v4).contains("CONSTRAINT chk_glc_target_exclusivity_and_fraction");
        assertThat(v4).contains("edge_fraction >= 0");
        assertThat(v4).contains("edge_fraction <= 1");

        // Internal settlement totals separate from optional city approach
        assertThat(v5).contains("settlement_total_distance_m");
        assertThat(v5).contains("settlement_total_time_s");
        assertThat(v5).contains("end_to_end_distance_m");
        assertThat(v5).contains("end_to_end_time_s");
        assertThat(v5).contains("CONSTRAINT chk_route_plans_internal_totals");
        assertThat(v5).contains("settlement_total_time_s = settlement_vehicle_time_s + handoff_time_s + pedestrian_time_s");
        assertThat(v5).contains("settlement_total_distance_m = settlement_vehicle_distance_m + pedestrian_distance_m");
        assertThat(v5).contains("CONSTRAINT chk_rhc_total_cost");
        assertThat(v5).contains("CHECK (total_cost_s = vehicle_time_s + handoff_penalty_s + pedestrian_time_s)");
        assertThat(v5).contains("FOREIGN KEY (graph_version_id, landmark_id) REFERENCES landmarks (graph_version_id, id)");

        assertThat(v6).contains("FOREIGN KEY (incident_id, active_route_plan_id) REFERENCES route_plans (incident_id, id)");
        assertThat(v7).contains("CONSTRAINT chk_path_reports_target_present");
    }

    @Test
    void v8EnablesRlsOnAllTablesHasNoDuplicateIndexesAndProtectsMetadataOnArchival() throws IOException {
        String v8 = readMigration("db/migration/V8__create_indexes_and_integrity_rules.sql");

        // RLS enabled on all 14 tables with zero permissive CREATE POLICY statements
        for (String table : ALL_TABLES) {
            assertThat(v8).contains("ALTER TABLE " + table + " ENABLE ROW LEVEL SECURITY;");
        }
        assertThat(v8).doesNotContain("CREATE POLICY");

        // Immutability freezes audit metadata on ACTIVE -> ARCHIVED and cross-table triggers exist
        assertThat(v8).contains("NEW.published_by IS DISTINCT FROM OLD.published_by");
        assertThat(v8).contains("NEW.published_at IS DISTINCT FROM OLD.published_at");
        assertThat(v8).contains("validate_route_plan_integrity");
        assertThat(v8).contains("validate_handoff_candidate_agreement");

        // Required indexes present and no duplicate index names or definitions
        assertThat(v8).contains("idx_graph_edges_version_source");
        assertThat(v8).contains("idx_graph_edges_version_target");
        assertThat(v8).contains("idx_emergency_responses_driver_status");
        assertThat(v8).contains("idx_emergency_responses_responder_status");
        assertThat(v8).contains("idx_emergency_responses_route_plan");
        assertThat(v8).contains("idx_path_reports_version_edge");
        assertThat(v8).contains("idx_path_reports_version_node");
        assertThat(v8).contains("idx_route_plan_segments_edge");
        assertThat(v8).contains("idx_route_plan_segments_landmark");

        Pattern idxPattern = Pattern.compile("CREATE\\s+(?:UNIQUE\\s+)?INDEX\\s+(\\S+)\\s+ON\\s+([^;]+);", Pattern.CASE_INSENSITIVE);
        Matcher matcher = idxPattern.matcher(v8);
        Set<String> names = new HashSet<>();
        Set<String> definitions = new HashSet<>();
        int count = 0;
        while (matcher.find()) {
            count++;
            String name = matcher.group(1).toLowerCase();
            String def = matcher.group(2).replaceAll("\\s+", " ").trim().toLowerCase();
            assertThat(names.add(name)).as("Duplicate index name: %s", name).isTrue();
            assertThat(definitions.add(def)).as("Duplicate index definition: %s", def).isTrue();
        }
        assertThat(count).isGreaterThanOrEqualTo(24);
    }

    private String readMigration(String classpathLocation) throws IOException {
        return new ClassPathResource(classpathLocation).getContentAsString(StandardCharsets.UTF_8);
    }
}
