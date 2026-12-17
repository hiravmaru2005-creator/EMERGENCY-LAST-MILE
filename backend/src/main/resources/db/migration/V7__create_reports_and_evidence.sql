-- V7: Community/responder path reports and supporting evidence

-- 13. path_reports: Field reports of blocked paths, dead ends, or accessibility changes.
-- Pending reports never alter trusted graph data directly; admins apply changes via a new graph version.
CREATE TABLE path_reports (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reported_by                 UUID NOT NULL REFERENCES app_users (user_id),
    graph_version_id            UUID NOT NULL REFERENCES graph_versions (id) ON DELETE RESTRICT,
    graph_node_id               UUID,
    graph_edge_id               UUID,
    report_type                 path_report_type NOT NULL,
    description                 TEXT NOT NULL,
    reported_location           extensions.geometry(Point,4326),
    status                      path_report_status NOT NULL DEFAULT 'PENDING',
    reviewed_by                 UUID REFERENCES app_users (user_id),
    reviewed_at                 TIMESTAMPTZ,
    review_notes                TEXT,
    applied_in_graph_version_id UUID REFERENCES graph_versions (id),
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_path_reports_geom_srid
        CHECK (
            reported_location IS NULL
            OR (extensions.ST_SRID(reported_location) = 4326 AND extensions.ST_IsValid(reported_location))
        ),
    CONSTRAINT chk_path_reports_target_present
        CHECK (graph_node_id IS NOT NULL OR graph_edge_id IS NOT NULL),
    CONSTRAINT chk_path_reports_review_metadata
        CHECK (
            status = 'PENDING'
            OR (reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL)
        ),
    CONSTRAINT chk_path_reports_applied_version
        CHECK (
            status <> 'APPLIED'
            OR applied_in_graph_version_id IS NOT NULL
        ),
    CONSTRAINT fk_path_reports_graph_node
        FOREIGN KEY (graph_version_id, graph_node_id) REFERENCES graph_nodes (graph_version_id, id),
    CONSTRAINT fk_path_reports_graph_edge
        FOREIGN KEY (graph_version_id, graph_edge_id) REFERENCES graph_edges (graph_version_id, id)
);

-- 14. report_evidence: Media/file references attached to a path report (binary media stored externally).
CREATE TABLE report_evidence (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    path_report_id  UUID NOT NULL REFERENCES path_reports (id) ON DELETE CASCADE,
    uploaded_by     UUID REFERENCES app_users (user_id),
    storage_path    TEXT NOT NULL,
    mime_type       VARCHAR(100) NOT NULL,
    file_size_bytes BIGINT,
    caption         TEXT,
    captured_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_report_evidence_file_size_positive
        CHECK (file_size_bytes IS NULL OR file_size_bytes > 0)
);
