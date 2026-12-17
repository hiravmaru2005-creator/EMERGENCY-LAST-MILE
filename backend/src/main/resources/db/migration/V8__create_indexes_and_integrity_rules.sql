-- V8: Spatial GiST indexes, partial unique constraints, operational B-tree indexes,
-- graph immutability triggers, cross-table route integrity triggers, and Row Level Security.

-- 1. GiST spatial indexes
CREATE INDEX idx_graph_nodes_geom
    ON graph_nodes USING GIST (geom);

CREATE INDEX idx_graph_edges_geom
    ON graph_edges USING GIST (geom);

CREATE INDEX idx_landmarks_geom
    ON landmarks USING GIST (geom);

CREATE INDEX idx_incidents_reported_location
    ON incidents USING GIST (reported_location);

CREATE INDEX idx_graph_location_connections_snapped_location
    ON graph_location_connections USING GIST (snapped_location);

CREATE INDEX idx_route_plans_vehicle_start_location
    ON route_plans USING GIST (vehicle_start_location);

CREATE INDEX idx_route_plans_city_approach_geometry
    ON route_plans USING GIST (city_approach_geometry);

CREATE INDEX idx_route_plan_segments_geometry_snapshot
    ON route_plan_segments USING GIST (geometry_snapshot);

CREATE INDEX idx_path_reports_reported_location
    ON path_reports USING GIST (reported_location);

-- 2. Partial unique indexes enforcing singletons
-- Only one graph version may be ACTIVE at any time.
CREATE UNIQUE INDEX uq_graph_versions_single_active
    ON graph_versions (status)
    WHERE status = 'ACTIVE';

-- At most one handoff candidate may be selected per route plan.
CREATE UNIQUE INDEX uq_route_handoff_one_selected
    ON route_handoff_candidates (route_plan_id)
    WHERE is_selected = TRUE;

-- 3. Operational B-tree indexes (non-duplicate)
CREATE INDEX idx_graph_nodes_version_handoff
    ON graph_nodes (graph_version_id, is_handoff_allowed, handoff_verification_status);

CREATE INDEX idx_graph_edges_version_status
    ON graph_edges (graph_version_id, status, vehicle_allowed, pedestrian_allowed);

CREATE INDEX idx_graph_edges_version_source
    ON graph_edges (graph_version_id, source_node_id);

CREATE INDEX idx_graph_edges_version_target
    ON graph_edges (graph_version_id, target_node_id);

CREATE INDEX idx_landmarks_version_node
    ON landmarks (graph_version_id, graph_node_id);

CREATE INDEX idx_incidents_status_reported_at
    ON incidents (status, reported_at DESC);

CREATE INDEX idx_glc_incident_mode
    ON graph_location_connections (incident_id, access_mode);

CREATE INDEX idx_route_plans_incident_status
    ON route_plans (incident_id, route_status);

CREATE INDEX idx_route_plans_version
    ON route_plans (graph_version_id);

CREATE INDEX idx_route_plans_handoff_node
    ON route_plans (graph_version_id, selected_handoff_node_id);

CREATE INDEX idx_route_plans_vehicle_profile
    ON route_plans (vehicle_profile_id);

CREATE INDEX idx_route_plan_segments_edge
    ON route_plan_segments (graph_version_id, graph_edge_id);

CREATE INDEX idx_route_plan_segments_landmark
    ON route_plan_segments (graph_version_id, landmark_id);

CREATE INDEX idx_emergency_responses_incident_status
    ON emergency_responses (incident_id, status);

CREATE INDEX idx_emergency_responses_driver_status
    ON emergency_responses (ambulance_driver_id, status);

CREATE INDEX idx_emergency_responses_responder_status
    ON emergency_responses (medical_responder_id, status);

CREATE INDEX idx_emergency_responses_route_plan
    ON emergency_responses (active_route_plan_id);

CREATE INDEX idx_path_reports_status_version
    ON path_reports (status, graph_version_id);

CREATE INDEX idx_path_reports_version_edge
    ON path_reports (graph_version_id, graph_edge_id);

CREATE INDEX idx_path_reports_version_node
    ON path_reports (graph_version_id, graph_node_id);

CREATE INDEX idx_path_reports_reported_by
    ON path_reports (reported_by);

CREATE INDEX idx_report_evidence_report
    ON report_evidence (path_report_id);

-- 4. Immutability rules for published (ACTIVE / ARCHIVED) graph versions
CREATE OR REPLACE FUNCTION enforce_graph_version_immutability()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_version_id UUID;
    v_status     graph_version_status;
BEGIN
    IF TG_TABLE_NAME = 'graph_versions' THEN
        IF TG_OP = 'DELETE' AND OLD.status <> 'DRAFT' THEN
            RAISE EXCEPTION 'Published graph version % cannot be deleted (status=%).', OLD.id, OLD.status;
        END IF;

        IF TG_OP = 'UPDATE' THEN
            IF OLD.status = 'ARCHIVED' THEN
                RAISE EXCEPTION 'Archived graph version % is immutable and cannot be modified.', OLD.id;
            END IF;

            IF OLD.status = 'DRAFT' AND NEW.status = 'ARCHIVED' THEN
                RAISE EXCEPTION 'Draft graph version % cannot skip ACTIVE and transition directly to ARCHIVED.', OLD.id;
            END IF;

            IF OLD.status = 'DRAFT' AND NEW.status = 'ACTIVE' AND (
                NEW.created_by IS DISTINCT FROM OLD.created_by
                OR NEW.created_at IS DISTINCT FROM OLD.created_at
            ) THEN
                RAISE EXCEPTION 'Draft graph version % audit creation metadata cannot be altered on publication.', OLD.id;
            END IF;

            IF OLD.status = 'ACTIVE' AND NEW.status <> 'ARCHIVED' THEN
                RAISE EXCEPTION 'Active graph version % is immutable and may only transition to ARCHIVED.', OLD.id;
            END IF;

            IF OLD.status = 'ACTIVE' AND (
                NEW.id IS DISTINCT FROM OLD.id
                OR NEW.version_number IS DISTINCT FROM OLD.version_number
                OR NEW.settlement_name IS DISTINCT FROM OLD.settlement_name
                OR NEW.city_name IS DISTINCT FROM OLD.city_name
                OR NEW.description IS DISTINCT FROM OLD.description
                OR NEW.created_by IS DISTINCT FROM OLD.created_by
                OR NEW.created_at IS DISTINCT FROM OLD.created_at
                OR NEW.published_by IS DISTINCT FROM OLD.published_by
                OR NEW.published_at IS DISTINCT FROM OLD.published_at
            ) THEN
                RAISE EXCEPTION 'Active graph version % metadata cannot be modified during archival.', OLD.id;
            END IF;
        END IF;

        RETURN COALESCE(NEW, OLD);
    END IF;

    v_version_id := COALESCE(NEW.graph_version_id, OLD.graph_version_id);

    SELECT status
    INTO v_status
    FROM graph_versions
    WHERE id = v_version_id;

    IF v_status IN ('ACTIVE', 'ARCHIVED') THEN
        RAISE EXCEPTION 'Cannot % rows in % for published graph version % (status=%). Create a new DRAFT graph version instead.',
            TG_OP, TG_TABLE_NAME, v_version_id, v_status;
    END IF;

    RETURN COALESCE(NEW, OLD);
END;
$$;

CREATE TRIGGER trg_graph_versions_immutable
    BEFORE UPDATE OR DELETE ON graph_versions
    FOR EACH ROW
    EXECUTE FUNCTION enforce_graph_version_immutability();

CREATE TRIGGER trg_graph_nodes_immutable
    BEFORE INSERT OR UPDATE OR DELETE ON graph_nodes
    FOR EACH ROW
    EXECUTE FUNCTION enforce_graph_version_immutability();

CREATE TRIGGER trg_graph_edges_immutable
    BEFORE INSERT OR UPDATE OR DELETE ON graph_edges
    FOR EACH ROW
    EXECUTE FUNCTION enforce_graph_version_immutability();

CREATE TRIGGER trg_landmarks_immutable
    BEFORE INSERT OR UPDATE OR DELETE ON landmarks
    FOR EACH ROW
    EXECUTE FUNCTION enforce_graph_version_immutability();

-- 5. Cross-table route integrity validation
-- Enforces connection access_mode, confirmation status, incident alignment, and handoff node approval.
CREATE OR REPLACE FUNCTION validate_route_plan_integrity()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_start_mode     access_mode;
    v_start_status   confirmation_status;
    v_start_incident UUID;
    v_inc_mode       access_mode;
    v_inc_status     confirmation_status;
    v_inc_incident   UUID;
    v_handoff_ok     BOOLEAN;
BEGIN
    IF NEW.vehicle_start_connection_id IS NOT NULL THEN
        SELECT access_mode, confirmation_status, incident_id
        INTO v_start_mode, v_start_status, v_start_incident
        FROM graph_location_connections
        WHERE id = NEW.vehicle_start_connection_id;

        IF v_start_mode <> 'VEHICLE' THEN
            RAISE EXCEPTION 'Route plan vehicle_start_connection_id % must have access_mode VEHICLE (found %).',
                NEW.vehicle_start_connection_id, v_start_mode;
        END IF;

        IF v_start_status = 'UNCONFIRMED' THEN
            RAISE EXCEPTION 'Route plan cannot use UNCONFIRMED vehicle_start_connection_id %.',
                NEW.vehicle_start_connection_id;
        END IF;

        IF v_start_incident IS NOT NULL AND v_start_incident <> NEW.incident_id THEN
            RAISE EXCEPTION 'vehicle_start_connection_id % belongs to incident %, not %.',
                NEW.vehicle_start_connection_id, v_start_incident, NEW.incident_id;
        END IF;
    END IF;

    IF NEW.incident_connection_id IS NOT NULL THEN
        SELECT access_mode, confirmation_status, incident_id
        INTO v_inc_mode, v_inc_status, v_inc_incident
        FROM graph_location_connections
        WHERE id = NEW.incident_connection_id;

        IF v_inc_mode <> 'PEDESTRIAN' THEN
            RAISE EXCEPTION 'Route plan incident_connection_id % must have access_mode PEDESTRIAN (found %).',
                NEW.incident_connection_id, v_inc_mode;
        END IF;

        IF v_inc_status = 'UNCONFIRMED' THEN
            RAISE EXCEPTION 'Route plan cannot use UNCONFIRMED incident_connection_id %.',
                NEW.incident_connection_id;
        END IF;

        IF v_inc_incident IS DISTINCT FROM NEW.incident_id THEN
            RAISE EXCEPTION 'incident_connection_id % must belong to route plan incident % (found %).',
                NEW.incident_connection_id, NEW.incident_id, v_inc_incident;
        END IF;
    END IF;

    IF NEW.selected_handoff_node_id IS NOT NULL THEN
        SELECT (is_handoff_allowed = TRUE AND handoff_verification_status = 'VERIFIED')
        INTO v_handoff_ok
        FROM graph_nodes
        WHERE id = NEW.selected_handoff_node_id;

        IF COALESCE(v_handoff_ok, FALSE) = FALSE THEN
            RAISE EXCEPTION 'selected_handoff_node_id % is not an approved and verified handoff node.',
                NEW.selected_handoff_node_id;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_route_plans_validate_integrity
    BEFORE INSERT OR UPDATE ON route_plans
    FOR EACH ROW
    EXECUTE FUNCTION validate_route_plan_integrity();

-- Enforces selected_handoff_node_id agreement with route_handoff_candidates (is_selected = TRUE) at commit time.
CREATE OR REPLACE FUNCTION validate_handoff_candidate_agreement()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_route_plan_id UUID;
    v_status        route_plan_status;
    v_plan_handoff  UUID;
    v_selected_node UUID;
BEGIN
    IF TG_TABLE_NAME = 'route_plans' THEN
        v_route_plan_id := COALESCE(NEW.id, OLD.id);
    ELSE
        v_route_plan_id := COALESCE(NEW.route_plan_id, OLD.route_plan_id);
    END IF;

    SELECT route_status, selected_handoff_node_id
    INTO v_status, v_plan_handoff
    FROM route_plans
    WHERE id = v_route_plan_id;

    IF NOT FOUND THEN
        RETURN NULL;
    END IF;

    SELECT graph_node_id
    INTO v_selected_node
    FROM route_handoff_candidates
    WHERE route_plan_id = v_route_plan_id
      AND is_selected = TRUE;

    IF v_selected_node IS NOT NULL AND v_plan_handoff IS DISTINCT FROM v_selected_node THEN
        RAISE EXCEPTION 'Route plan % selected_handoff_node_id (%) disagrees with selected candidate node (%).',
            v_route_plan_id, v_plan_handoff, v_selected_node;
    END IF;

    IF v_status = 'CALCULATED' AND v_selected_node IS NULL THEN
        RAISE EXCEPTION 'CALCULATED route plan % must have a selected row in route_handoff_candidates.',
            v_route_plan_id;
    END IF;

    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER trg_route_plans_handoff_agreement
    AFTER INSERT OR UPDATE OF route_status, selected_handoff_node_id ON route_plans
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    EXECUTE FUNCTION validate_handoff_candidate_agreement();

CREATE CONSTRAINT TRIGGER trg_rhc_handoff_agreement
    AFTER INSERT OR UPDATE OF is_selected, graph_node_id OR DELETE ON route_handoff_candidates
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    EXECUTE FUNCTION validate_handoff_candidate_agreement();

-- 6. Supabase Row Level Security (default-deny for PostgREST anon/authenticated; Spring Boot connects via privileged role)
ALTER TABLE app_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE vehicle_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE graph_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE graph_nodes ENABLE ROW LEVEL SECURITY;
ALTER TABLE graph_edges ENABLE ROW LEVEL SECURITY;
ALTER TABLE landmarks ENABLE ROW LEVEL SECURITY;
ALTER TABLE incidents ENABLE ROW LEVEL SECURITY;
ALTER TABLE graph_location_connections ENABLE ROW LEVEL SECURITY;
ALTER TABLE route_plans ENABLE ROW LEVEL SECURITY;
ALTER TABLE route_handoff_candidates ENABLE ROW LEVEL SECURITY;
ALTER TABLE route_plan_segments ENABLE ROW LEVEL SECURITY;
ALTER TABLE emergency_responses ENABLE ROW LEVEL SECURITY;
ALTER TABLE path_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE report_evidence ENABLE ROW LEVEL SECURITY;
