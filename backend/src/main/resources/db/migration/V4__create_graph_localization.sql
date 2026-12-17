-- V4: Shared graph localization table (graph_location_connections)

-- 8. graph_location_connections: Maps arbitrary coordinates (ambulance starts, incidents) onto a graph node or edge.
CREATE TABLE graph_location_connections (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    graph_version_id       UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    incident_id            UUID REFERENCES incidents (id) ON DELETE CASCADE,
    connection_target_type connection_target_type NOT NULL,
    access_mode            access_mode NOT NULL,
    graph_node_id          UUID,
    graph_edge_id          UUID,
    edge_fraction          NUMERIC(7,6),
    snapped_location       extensions.geometry(Point,4326) NOT NULL,
    snap_distance_m        NUMERIC(10,2) NOT NULL,
    confirmation_status    confirmation_status NOT NULL DEFAULT 'UNCONFIRMED',
    confirmed_by           UUID REFERENCES app_users (user_id),
    confirmed_at           TIMESTAMPTZ,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_graph_location_connections_version_id UNIQUE (graph_version_id, id),
    CONSTRAINT chk_glc_geom_srid
        CHECK (extensions.ST_SRID(snapped_location) = 4326 AND extensions.ST_IsValid(snapped_location)),
    CONSTRAINT chk_glc_snap_distance_nonneg
        CHECK (snap_distance_m >= 0),
    CONSTRAINT chk_glc_target_exclusivity_and_fraction
        CHECK (
            (
                connection_target_type = 'NODE'
                AND graph_node_id IS NOT NULL
                AND graph_edge_id IS NULL
                AND edge_fraction IS NULL
            )
            OR (
                connection_target_type = 'EDGE'
                AND graph_edge_id IS NOT NULL
                AND graph_node_id IS NULL
                AND edge_fraction IS NOT NULL
                AND edge_fraction >= 0
                AND edge_fraction <= 1
            )
        ),
    CONSTRAINT chk_glc_confirmation_metadata
        CHECK (
            confirmation_status = 'UNCONFIRMED'
            OR (confirmed_by IS NOT NULL AND confirmed_at IS NOT NULL)
        ),
    CONSTRAINT fk_glc_graph_node
        FOREIGN KEY (graph_version_id, graph_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT fk_glc_graph_edge
        FOREIGN KEY (graph_version_id, graph_edge_id) REFERENCES graph_edges (graph_version_id, id)
);
