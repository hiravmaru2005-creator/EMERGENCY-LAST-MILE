-- V3: Landmarks (tied to versioned graph nodes) and emergency incidents

-- 6. landmarks: Recognizable settlement reference points for localization and walking instructions.
CREATE TABLE landmarks (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    graph_version_id    UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    graph_node_id       UUID NOT NULL,
    name                VARCHAR(150) NOT NULL,
    local_name          VARCHAR(150),
    landmark_type       landmark_type NOT NULL,
    geom                extensions.geometry(Point,4326) NOT NULL,
    description         TEXT,
    verification_status verification_status NOT NULL DEFAULT 'UNVERIFIED',
    verified_by         UUID REFERENCES app_users (user_id),
    verified_at         TIMESTAMPTZ,
    is_active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_landmarks_version_id UNIQUE (graph_version_id, id),
    CONSTRAINT chk_landmarks_geom_srid
        CHECK (extensions.ST_SRID(geom) = 4326 AND extensions.ST_IsValid(geom)),
    CONSTRAINT fk_landmarks_graph_node
        FOREIGN KEY (graph_version_id, graph_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT chk_landmarks_verified_metadata
        CHECK (
            verification_status <> 'VERIFIED'
            OR (verified_by IS NOT NULL AND verified_at IS NOT NULL)
        )
);

-- 7. incidents: Emergency incident reports from authenticated community members (no patient names or medical records).
-- reported_location preserves the original user-confirmed coordinate separately from snapped graph coordinates.
CREATE TABLE incidents (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reported_by          UUID NOT NULL REFERENCES app_users (user_id),
    reported_location    extensions.geometry(Point,4326) NOT NULL,
    nearest_landmark_id  UUID REFERENCES landmarks (id),
    location_description TEXT,
    severity             VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    status               incident_status NOT NULL DEFAULT 'REPORTED',
    pin_confirmed        BOOLEAN NOT NULL DEFAULT FALSE,
    pin_confirmed_by     UUID REFERENCES app_users (user_id),
    pin_confirmed_at     TIMESTAMPTZ,
    reported_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_incidents_geom_srid
        CHECK (extensions.ST_SRID(reported_location) = 4326 AND extensions.ST_IsValid(reported_location)),
    CONSTRAINT chk_incidents_pin_confirmed_metadata
        CHECK (
            pin_confirmed = FALSE
            OR (pin_confirmed_by IS NOT NULL AND pin_confirmed_at IS NOT NULL)
        )
);
