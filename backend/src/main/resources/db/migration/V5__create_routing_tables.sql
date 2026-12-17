-- V5: Multi-modal routing tables (route_plans, route_handoff_candidates, route_plan_segments)

-- 9. route_plans: End-to-end ambulance-to-incident multi-modal route plans.
-- Internal settlement model: settlement_total_time_s = settlement_vehicle_time_s + handoff_time_s + pedestrian_time_s.
-- External city approach metrics remain optional and separate from internal settlement totals.
CREATE TABLE route_plans (
    id                            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id                   UUID NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    graph_version_id              UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    vehicle_profile_id            UUID NOT NULL REFERENCES vehicle_profiles (id),
    planned_by                    UUID REFERENCES app_users (user_id),
    vehicle_start_location        extensions.geometry(Point,4326) NOT NULL,
    vehicle_start_connection_id   UUID,
    incident_connection_id        UUID,
    selected_handoff_node_id      UUID,
    route_status                  route_plan_status NOT NULL DEFAULT 'PENDING',
    city_approach_provider        VARCHAR(80),
    city_approach_geometry        extensions.geometry(LineString,4326),
    city_approach_distance_m      NUMERIC(10,2),
    city_approach_time_s          INTEGER,
    settlement_vehicle_distance_m NUMERIC(10,2),
    settlement_vehicle_time_s     INTEGER,
    handoff_time_s                INTEGER,
    pedestrian_distance_m         NUMERIC(10,2),
    pedestrian_time_s             INTEGER,
    settlement_total_distance_m   NUMERIC(10,2),
    settlement_total_time_s       INTEGER,
    end_to_end_distance_m         NUMERIC(10,2),
    end_to_end_time_s             INTEGER,
    failure_reason                TEXT,
    calculated_at                 TIMESTAMPTZ,
    created_at                    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_route_plans_version_id UNIQUE (graph_version_id, id),
    CONSTRAINT uq_route_plans_incident_id UNIQUE (incident_id, id),
    CONSTRAINT chk_route_plans_geom_srid
        CHECK (
            extensions.ST_SRID(vehicle_start_location) = 4326
            AND extensions.ST_IsValid(vehicle_start_location)
            AND (
                city_approach_geometry IS NULL
                OR (
                    extensions.ST_SRID(city_approach_geometry) = 4326
                    AND extensions.ST_IsValid(city_approach_geometry)
                    AND extensions.ST_NumPoints(city_approach_geometry) >= 2
                )
            )
        ),
    CONSTRAINT chk_route_plans_nonneg_metrics
        CHECK (
            (city_approach_distance_m IS NULL OR city_approach_distance_m >= 0)
            AND (city_approach_time_s IS NULL OR city_approach_time_s >= 0)
            AND (settlement_vehicle_distance_m IS NULL OR settlement_vehicle_distance_m >= 0)
            AND (settlement_vehicle_time_s IS NULL OR settlement_vehicle_time_s >= 0)
            AND (handoff_time_s IS NULL OR handoff_time_s >= 0)
            AND (pedestrian_distance_m IS NULL OR pedestrian_distance_m >= 0)
            AND (pedestrian_time_s IS NULL OR pedestrian_time_s >= 0)
            AND (settlement_total_distance_m IS NULL OR settlement_total_distance_m >= 0)
            AND (settlement_total_time_s IS NULL OR settlement_total_time_s >= 0)
            AND (end_to_end_distance_m IS NULL OR end_to_end_distance_m >= 0)
            AND (end_to_end_time_s IS NULL OR end_to_end_time_s >= 0)
        ),
    CONSTRAINT chk_route_plans_internal_totals
        CHECK (
            (
                settlement_total_time_s IS NULL
                OR (
                    settlement_vehicle_time_s IS NOT NULL
                    AND handoff_time_s IS NOT NULL
                    AND pedestrian_time_s IS NOT NULL
                    AND settlement_total_time_s = settlement_vehicle_time_s + handoff_time_s + pedestrian_time_s
                )
            )
            AND (
                settlement_total_distance_m IS NULL
                OR (
                    settlement_vehicle_distance_m IS NOT NULL
                    AND pedestrian_distance_m IS NOT NULL
                    AND settlement_total_distance_m = settlement_vehicle_distance_m + pedestrian_distance_m
                )
            )
        ),
    CONSTRAINT chk_route_plans_end_to_end_totals
        CHECK (
            (
                end_to_end_time_s IS NULL
                OR (
                    city_approach_time_s IS NOT NULL
                    AND settlement_total_time_s IS NOT NULL
                    AND end_to_end_time_s = city_approach_time_s + settlement_total_time_s
                )
            )
            AND (
                end_to_end_distance_m IS NULL
                OR (
                    city_approach_distance_m IS NOT NULL
                    AND settlement_total_distance_m IS NOT NULL
                    AND end_to_end_distance_m = city_approach_distance_m + settlement_total_distance_m
                )
            )
        ),
    CONSTRAINT chk_route_plans_calculated_integrity
        CHECK (
            route_status <> 'CALCULATED'
            OR (
                vehicle_start_connection_id IS NOT NULL
                AND incident_connection_id IS NOT NULL
                AND selected_handoff_node_id IS NOT NULL
                AND settlement_vehicle_distance_m IS NOT NULL
                AND settlement_vehicle_time_s IS NOT NULL
                AND handoff_time_s IS NOT NULL
                AND pedestrian_distance_m IS NOT NULL
                AND pedestrian_time_s IS NOT NULL
                AND settlement_total_distance_m IS NOT NULL
                AND settlement_total_time_s IS NOT NULL
                AND calculated_at IS NOT NULL
            )
        ),
    CONSTRAINT fk_route_plans_vehicle_start_conn
        FOREIGN KEY (graph_version_id, vehicle_start_connection_id) REFERENCES graph_location_connections (graph_version_id, id),
    CONSTRAINT fk_route_plans_incident_conn
        FOREIGN KEY (graph_version_id, incident_connection_id) REFERENCES graph_location_connections (graph_version_id, id),
    CONSTRAINT fk_route_plans_selected_handoff_node
        FOREIGN KEY (graph_version_id, selected_handoff_node_id) REFERENCES graph_nodes (graph_version_id, id)
);

-- 10. route_handoff_candidates: Evaluated handoff nodes per route plan (max one selected per plan).
CREATE TABLE route_handoff_candidates (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    route_plan_id         UUID NOT NULL,
    graph_version_id      UUID NOT NULL,
    graph_node_id         UUID NOT NULL,
    vehicle_distance_m    NUMERIC(10,2) NOT NULL,
    vehicle_time_s        INTEGER NOT NULL,
    handoff_penalty_s     INTEGER NOT NULL,
    pedestrian_distance_m NUMERIC(10,2) NOT NULL,
    pedestrian_time_s     INTEGER NOT NULL,
    total_cost_s          INTEGER NOT NULL,
    candidate_rank        INTEGER NOT NULL,
    is_selected           BOOLEAN NOT NULL DEFAULT FALSE,
    selection_reason      TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_route_handoff_candidates_plan_node UNIQUE (route_plan_id, graph_node_id),
    CONSTRAINT chk_rhc_nonneg_metrics
        CHECK (
            vehicle_distance_m >= 0
            AND vehicle_time_s >= 0
            AND handoff_penalty_s >= 0
            AND pedestrian_distance_m >= 0
            AND pedestrian_time_s >= 0
            AND total_cost_s >= 0
            AND candidate_rank > 0
        ),
    CONSTRAINT chk_rhc_total_cost
        CHECK (total_cost_s = vehicle_time_s + handoff_penalty_s + pedestrian_time_s),
    CONSTRAINT fk_rhc_route_plan
        FOREIGN KEY (graph_version_id, route_plan_id) REFERENCES route_plans (graph_version_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_rhc_graph_node
        FOREIGN KEY (graph_version_id, graph_node_id) REFERENCES graph_nodes (graph_version_id, id)
);

-- 11. route_plan_segments: Ordered geometric/topological legs of a route plan.
CREATE TABLE route_plan_segments (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    route_plan_id     UUID NOT NULL,
    graph_version_id  UUID NOT NULL,
    sequence_no       INTEGER NOT NULL,
    segment_mode      route_segment_mode NOT NULL,
    graph_edge_id     UUID,
    from_node_id      UUID,
    to_node_id        UUID,
    geometry_snapshot extensions.geometry(LineString,4326) NOT NULL,
    distance_m        NUMERIC(10,2) NOT NULL,
    estimated_time_s  INTEGER NOT NULL,
    instruction_text  TEXT,
    landmark_id       UUID,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_route_plan_segments_plan_seq UNIQUE (route_plan_id, sequence_no),
    CONSTRAINT chk_rps_seq_positive CHECK (sequence_no > 0),
    CONSTRAINT chk_rps_geom_valid
        CHECK (
            extensions.ST_SRID(geometry_snapshot) = 4326
            AND extensions.ST_IsValid(geometry_snapshot)
            AND extensions.ST_NumPoints(geometry_snapshot) >= 2
        ),
    CONSTRAINT chk_rps_nonneg_metrics CHECK (distance_m >= 0 AND estimated_time_s >= 0),
    CONSTRAINT chk_rps_edge_required_for_graph_modes
        CHECK (segment_mode = 'CITY_APPROACH' OR graph_edge_id IS NOT NULL),
    CONSTRAINT fk_rps_route_plan
        FOREIGN KEY (graph_version_id, route_plan_id) REFERENCES route_plans (graph_version_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_rps_graph_edge
        FOREIGN KEY (graph_version_id, graph_edge_id) REFERENCES graph_edges (graph_version_id, id),
    CONSTRAINT fk_rps_from_node
        FOREIGN KEY (graph_version_id, from_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT fk_rps_to_node
        FOREIGN KEY (graph_version_id, to_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT fk_rps_landmark
        FOREIGN KEY (graph_version_id, landmark_id) REFERENCES landmarks (graph_version_id, id)
);
