package com.emergencylastmile.graph;

import static org.assertj.core.api.Assertions.assertThat;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.config.GeometryConfig;
import com.emergencylastmile.graph.entity.Directionality;
import com.emergencylastmile.graph.entity.GraphEdge;
import com.emergencylastmile.graph.entity.GraphNode;
import com.emergencylastmile.graph.entity.GraphVersion;
import com.emergencylastmile.handoff.entity.RouteHandoffCandidate;
import com.emergencylastmile.handoff.entity.RoutePlan;
import com.emergencylastmile.handoff.entity.RoutePlanSegment;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.landmark.entity.Landmark;
import com.emergencylastmile.localization.entity.GraphLocationConnection;
import com.emergencylastmile.reports.entity.PathReport;
import com.emergencylastmile.reports.entity.ReportEvidence;
import com.emergencylastmile.response.entity.EmergencyResponse;
import com.emergencylastmile.vehicle.entity.VehicleProfile;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;

class JpaEntityMappingVerificationTest {

    private static final Map<Class<?>, String> ALL_ENTITIES = Map.ofEntries(
            Map.entry(AppUser.class, "app_users"),
            Map.entry(VehicleProfile.class, "vehicle_profiles"),
            Map.entry(GraphVersion.class, "graph_versions"),
            Map.entry(GraphNode.class, "graph_nodes"),
            Map.entry(GraphEdge.class, "graph_edges"),
            Map.entry(Landmark.class, "landmarks"),
            Map.entry(Incident.class, "incidents"),
            Map.entry(GraphLocationConnection.class, "graph_location_connections"),
            Map.entry(RoutePlan.class, "route_plans"),
            Map.entry(RouteHandoffCandidate.class, "route_handoff_candidates"),
            Map.entry(RoutePlanSegment.class, "route_plan_segments"),
            Map.entry(EmergencyResponse.class, "emergency_responses"),
            Map.entry(PathReport.class, "path_reports"),
            Map.entry(ReportEvidence.class, "report_evidence")
    );

    @Test
    void allFourteenEntitiesHaveExpectedTableNamesAndUuidIdentifiers() {
        assertThat(ALL_ENTITIES).hasSize(14);

        for (Map.Entry<Class<?>, String> entry : ALL_ENTITIES.entrySet()) {
            Class<?> entityClass = entry.getKey();
            Table table = entityClass.getAnnotation(Table.class);
            assertThat(table).isNotNull();
            assertThat(table.name()).isEqualTo(entry.getValue());

            List<Field> idFields = List.of(entityClass.getDeclaredFields()).stream()
                    .filter(f -> f.isAnnotationPresent(Id.class))
                    .toList();
            assertThat(idFields).hasSize(1);
            Field idField = idFields.get(0);
            assertThat(idField.getType()).isEqualTo(UUID.class);

            if (entityClass.equals(AppUser.class)) {
                assertThat(idField.isAnnotationPresent(GeneratedValue.class)).isFalse();
            } else {
                GeneratedValue gv = idField.getAnnotation(GeneratedValue.class);
                assertThat(gv).isNotNull();
                assertThat(gv.strategy()).isEqualTo(GenerationType.UUID);
            }
        }
    }

    @Test
    void allEnumFieldsUsePostgreSqlEnumJdbcTypeAndStandardizedValues() {
        assertThat(Directionality.values())
                .containsExactly(
                        Directionality.BIDIRECTIONAL,
                        Directionality.FORWARD_ONLY,
                        Directionality.REVERSE_ONLY);

        assertThat(UserRole.values())
                .containsExactly(
                        UserRole.COMMUNITY_MEMBER,
                        UserRole.AMBULANCE_DRIVER,
                        UserRole.MEDICAL_RESPONDER,
                        UserRole.MAP_ADMINISTRATOR);

        for (Class<?> entityClass : ALL_ENTITIES.keySet()) {
            for (Field field : entityClass.getDeclaredFields()) {
                if (field.getType().isEnum()) {
                    Enumerated enumerated = field.getAnnotation(Enumerated.class);
                    JdbcType jdbcType = field.getAnnotation(JdbcType.class);
                    Column column = field.getAnnotation(Column.class);
                    assertThat(enumerated).isNotNull();
                    assertThat(enumerated.value()).isEqualTo(EnumType.STRING);
                    assertThat(jdbcType).isNotNull();
                    assertThat(jdbcType.value()).isEqualTo(PostgreSQLEnumJdbcType.class);
                    assertThat(column).isNotNull();
                    assertThat(column.columnDefinition()).isNotBlank();
                }

                if (field.isAnnotationPresent(ManyToOne.class)) {
                    assertThat(field.getAnnotation(ManyToOne.class).fetch()).isEqualTo(FetchType.LAZY);
                }

                assertThat(field.isAnnotationPresent(OneToMany.class))
                        .as("Avoid bidirectional @OneToMany collections on %s.%s", entityClass.getSimpleName(), field.getName())
                        .isFalse();
            }
        }
    }

    @Test
    void correctedSchemaFieldsMatchBetweenEntitiesAndSqlColumns() throws NoSuchFieldException {
        // GraphEdge uses min_width_m, width_m (nullable), has_steps, vehicle_allowed, pedestrian_allowed
        assertThat(GraphEdge.class.getDeclaredField("minWidthM").getAnnotation(Column.class).name())
                .isEqualTo("min_width_m");
        Column widthCol = GraphEdge.class.getDeclaredField("widthM").getAnnotation(Column.class);
        assertThat(widthCol.name()).isEqualTo("width_m");
        assertThat(widthCol.nullable()).isTrue();
        assertThat(GraphEdge.class.getDeclaredField("hasSteps").getAnnotation(Column.class).name())
                .isEqualTo("has_steps");
        assertThat(GraphEdge.class.getDeclaredField("vehicleAllowed").getAnnotation(Column.class).name())
                .isEqualTo("vehicle_allowed");
        assertThat(GraphEdge.class.getDeclaredField("pedestrianAllowed").getAnnotation(Column.class).name())
                .isEqualTo("pedestrian_allowed");

        // GraphNode uses high_congestion and omits redundant node accessibility/base penalty fields
        assertThat(GraphNode.class.getDeclaredField("highCongestion").getAnnotation(Column.class).name())
                .isEqualTo("high_congestion");
        assertThat(List.of(GraphNode.class.getDeclaredFields()).stream().map(Field::getName))
                .doesNotContain("vehicleAccessible", "pedestrianAccessible", "handoffPenaltySeconds");

        // VehicleProfile uses unambiguous width_meters and default_speed_mps = 5.50
        assertThat(VehicleProfile.class.getDeclaredField("widthMeters").getAnnotation(Column.class).name())
                .isEqualTo("width_meters");
        assertThat(new VehicleProfile().getDefaultSpeedMps()).isEqualByComparingTo(new BigDecimal("5.50"));

        // RoutePlan separates internal settlement totals from optional external city approach
        assertThat(RoutePlan.class.getDeclaredField("settlementTotalTimeS").getAnnotation(Column.class).name())
                .isEqualTo("settlement_total_time_s");
        assertThat(RoutePlan.class.getDeclaredField("settlementTotalDistanceM").getAnnotation(Column.class).name())
                .isEqualTo("settlement_total_distance_m");
        assertThat(RoutePlan.class.getDeclaredField("endToEndTimeS").getAnnotation(Column.class).name())
                .isEqualTo("end_to_end_time_s");
    }

    @Test
    void spatialColumnsUseJtsPointOrLineStringWithExtensionsSchemaSrid4326() {
        List<Field> spatialFields = ALL_ENTITIES.keySet().stream()
                .flatMap(c -> List.of(c.getDeclaredFields()).stream())
                .filter(f -> f.getType().equals(Point.class) || f.getType().equals(LineString.class))
                .toList();

        assertThat(spatialFields).hasSize(9);

        for (Field spatialField : spatialFields) {
            Column col = spatialField.getAnnotation(Column.class);
            assertThat(col).isNotNull();
            if (spatialField.getType().equals(Point.class)) {
                assertThat(col.columnDefinition()).isEqualTo("extensions.geometry(Point,4326)");
            } else {
                assertThat(col.columnDefinition()).isEqualTo("extensions.geometry(LineString,4326)");
            }
        }

        GeometryFactory factory = new GeometryConfig().geometryFactory();
        Point p = factory.createPoint(new Coordinate(72.8536, 19.0422));
        LineString line = factory.createLineString(new Coordinate[]{
                new Coordinate(72.8536, 19.0422),
                new Coordinate(72.8546, 19.0432)
        });
        assertThat(p.getSRID()).isEqualTo(4326);
        assertThat(line.getSRID()).isEqualTo(4326);
    }
}
