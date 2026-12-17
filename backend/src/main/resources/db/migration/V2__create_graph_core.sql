-- V2: Core versioned topological graph tables (graph_versions, graph_nodes, graph_edges)

-- 3. graph_versions: Versioned snapshots of settlement road and pedestrian networks.
CREATE TABLE graph_versions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version_number  INTEGER NOT NULL UNIQUE,
    settlement_name VARCHAR(120) NOT NULL DEFAULT 'Dharavi',
    city_name       VARCHAR(120) NOT NULL DEFAULT 'Mumbai',
    status          graph_version_status NOT NULL DEFAULT 'DRAFT',
    description     TEXT,
    created_by      UUID REFERENCES app_users (user_id),
    published_by    UUID REFERENCES app_users (user_id),
    published_at    TIMESTAMPTZ,
    archived_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_graph_versions_version_positive
        CHECK (version_number > 0),
    CONSTRAINT chk_graph_versions_published_metadata
        CHECK (
            status = 'DRAFT'
            OR (published_by IS NOT NULL AND published_at IS NOT NULL)
        ),
    CONSTRAINT chk_graph_versions_archived_metadata
        CHECK (
            status <> 'ARCHIVED'
            OR archived_at IS NOT NULL
        )
);

-- 4. graph_nodes: Topological vertices and administrator-verified vehicle-to-pedestrian handoff points.
-- Edge connectivity (via Dijkstra) determines vehicle/pedestrian reachability; nodes store handoff approval and congestion only.
CREATE TABLE graph_nodes (
    id                             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    graph_version_id               UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    node_code                      VARCHAR(80) NOT NULL,
    node_type                      graph_node_type NOT NULL,
    geom                           extensions.geometry(Point,4326) NOT NULL,
    is_handoff_allowed             BOOLEAN NOT NULL DEFAULT FALSE,
    handoff_verification_status    verification_status NOT NULL DEFAULT 'UNVERIFIED',
    handoff_verified_by            UUID REFERENCES app_users (user_id),
    handoff_verified_at            TIMESTAMPTZ,
    verified_road_width_m          NUMERIC(5,2),
    has_verified_junction_shoulder BOOLEAN NOT NULL DEFAULT FALSE,
    high_congestion                BOOLEAN NOT NULL DEFAULT FALSE,
    notes                          TEXT,
    created_at                     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_graph_nodes_version_id UNIQUE (graph_version_id, id),
    CONSTRAINT uq_graph_nodes_version_code UNIQUE (graph_version_id, node_code),
    CONSTRAINT chk_graph_nodes_geom_srid
        CHECK (extensions.ST_SRID(geom) = 4326 AND extensions.ST_IsValid(geom)),
    CONSTRAINT chk_graph_nodes_width_nonneg
        CHECK (verified_road_width_m IS NULL OR verified_road_width_m >= 0),
    CONSTRAINT chk_graph_nodes_verified_metadata
        CHECK (
            handoff_verification_status <> 'VERIFIED'
            OR (handoff_verified_by IS NOT NULL AND handoff_verified_at IS NOT NULL)
        ),
    CONSTRAINT chk_graph_nodes_handoff_safety
        CHECK (
            is_handoff_allowed = FALSE
            OR (
                handoff_verification_status = 'VERIFIED'
                AND handoff_verified_by IS NOT NULL
                AND handoff_verified_at IS NOT NULL
                AND (
                    (verified_road_width_m IS NOT NULL AND verified_road_width_m >= 3.50)
                    OR has_verified_junction_shoulder = TRUE
                )
            )
        )
);

-- 5. graph_edges: Directed/bidirectional edges within a graph version.
-- min_width_m = minimum verified vehicle clearance (required when vehicle_allowed = TRUE).
-- width_m     = pedestrian path width (nullable; unknown pedestrian width uses conservative tight-alley cost).
CREATE TABLE graph_edges (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    graph_version_id    UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    edge_code           VARCHAR(80) NOT NULL,
    source_node_id      UUID NOT NULL,
    target_node_id      UUID NOT NULL,
    edge_type           edge_type NOT NULL,
    geom                extensions.geometry(LineString,4326) NOT NULL,
    length_m            NUMERIC(10,2) NOT NULL,
    min_width_m         NUMERIC(5,2),
    width_m             NUMERIC(5,2),
    slope_percent       NUMERIC(5,2),
    has_steps           BOOLEAN NOT NULL DEFAULT FALSE,
    vehicle_allowed     BOOLEAN NOT NULL DEFAULT FALSE,
    pedestrian_allowed  BOOLEAN NOT NULL DEFAULT TRUE,
    directionality      directionality NOT NULL DEFAULT 'BIDIRECTIONAL',
    status              edge_status NOT NULL DEFAULT 'OPEN',
    data_source         VARCHAR(100),
    verified_by         UUID REFERENCES app_users (user_id),
    verified_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_graph_edges_version_id UNIQUE (graph_version_id, id),
    CONSTRAINT uq_graph_edges_version_code UNIQUE (graph_version_id, edge_code),
    CONSTRAINT chk_graph_edges_no_self_loop CHECK (source_node_id <> target_node_id),
    CONSTRAINT chk_graph_edges_geom_valid
        CHECK (
            extensions.ST_SRID(geom) = 4326
            AND extensions.ST_IsValid(geom)
            AND extensions.ST_NumPoints(geom) >= 2
        ),
    CONSTRAINT chk_graph_edges_length_positive CHECK (length_m > 0),
    CONSTRAINT chk_graph_edges_min_width_positive CHECK (min_width_m IS NULL OR min_width_m > 0),
    CONSTRAINT chk_graph_edges_width_positive CHECK (width_m IS NULL OR width_m > 0),
    CONSTRAINT chk_graph_edges_vehicle_clearance
        CHECK (vehicle_allowed = FALSE OR min_width_m IS NOT NULL),
    CONSTRAINT fk_graph_edges_source_node
        FOREIGN KEY (graph_version_id, source_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT fk_graph_edges_target_node
        FOREIGN KEY (graph_version_id, target_node_id) REFERENCES graph_nodes (graph_version_id, id)
);
