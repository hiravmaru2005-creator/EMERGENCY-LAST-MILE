# Database Schema Overview (V1)

## 1. PostgreSQL & PostGIS Setup

- **Database Engine:** Supabase PostgreSQL with PostGIS installed in the `extensions` schema.
- **Spatial Reference System:** WGS 84 (`SRID 4326`), stored using schema-qualified `extensions.geometry(Point,4326)` and `extensions.geometry(LineString,4326)`.
- **Metric Distance Rule:** Never compute distances in metres by subtracting latitude/longitude degrees. Spatial distance calculations must use PostGIS `::extensions.geography` casts or an appropriate metric projection.
- **Schema Migration Authority:** Flyway (`spring.jpa.hibernate.ddl-auto=validate`). Hibernate never creates or alters tables directly.
- **PostGIS Prerequisite Check:** `V1__create_enums_and_identity.sql` verifies that `postgis` exists in `pg_extension` under schema `extensions` and raises an exception if missing or misplaced.
- **JDBC Search Path:** `application.yml` configures `spring.datasource.hikari.connection-init-sql: SET search_path TO public, extensions`. Flyway and pooled backend connections should use a direct/session PostgreSQL connection (port `5432`) rather than PgBouncer transaction-mode pooling (port `6543`).

### Environment Variables

Defined in `backend/.env.example` (never commit real `.env` secrets or expose `service_role` keys to `frontend/`):

| Variable | Purpose | Default (`application.yml`) |
|---|---|---|
| `DB_URL` | PostgreSQL JDBC URL (use port `5432` direct/session pooler for Flyway) | `jdbc:postgresql://localhost:5432/postgres` |
| `DB_USERNAME` | PostgreSQL username | `postgres` |
| `DB_PASSWORD` | PostgreSQL password | *(empty)* |
| `PORT` | Spring Boot HTTP server port | `8080` |
| `SPRING_PROFILES_ACTIVE` | Optional Spring profile (e.g. `local`) | *(none)* |
| `RUN_POSTGRES_INTEGRATION_TESTS` | Set to `true` to execute live PostgreSQL integration tests | *(unset / skipped)* |
| `SUPABASE_ISSUER_URI` / `SUPABASE_JWKS_URI` | Supabase Auth token verification (required; see [authentication-and-authorization.md](../security/authentication-and-authorization.md)) | *(none, startup fails)* |
| `SUPABASE_EXPECTED_AUDIENCE` | Required access-token audience | `authenticated` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated exact frontend origins | *(none)* |

---

## 2. Security, RLS, and `app_users` Provisioning

- **Row Level Security (RLS):** `V8` enables `ROW LEVEL SECURITY` on all 14 `public` tables with **zero permissive `anon` or `authenticated` policies** (default-deny for direct Supabase PostgREST access).
- **Backend Database Role:** Spring Boot and Flyway currently share one privileged PostgreSQL role (`DB_USERNAME`, e.g. `postgres`), which bypasses RLS. This is temporary. The intended design (planned, not yet implemented) is a dedicated restricted runtime role with `NOBYPASSRLS` that owns no schema objects, with a separate migration account used only by Flyway.
- **Application Authorization:** Enabling RLS does not replace backend authorization. Since Phase 4A, Spring Boot verifies Supabase Auth JWTs and enforces role permissions (`COMMUNITY_MEMBER`, `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER`, `MAP_ADMINISTRATOR`) loaded from `app_users` on every request. Because the backend connects as the table owner (bypassing RLS), this is currently the only enforcement layer on the API path.
- **`app_users` Provisioning:** `app_users.user_id` references `auth.users(id)` (`ON DELETE CASCADE`). No passwords are stored in `app_users`. A Supabase Auth account must exist before creating the application profile. `POST /api/v1/auth/provision` creates a `COMMUNITY_MEMBER` profile from the verified JWT `sub` claim using `INSERT … ON CONFLICT (user_id) DO NOTHING` (idempotent, race-safe, role hard-coded). `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER` and `MAP_ADMINISTRATOR` are assigned only through the manual database-owner procedure in [authentication-and-authorization.md](../security/authentication-and-authorization.md). No schema change was required.

---

## 3. Flyway Migration Sequence

| Order | Migration File | Purpose |
|---|---|---|
| 1 | `V1__create_enums_and_identity.sql` | PostGIS `extensions` prerequisite check, 17 PostgreSQL ENUM types, `app_users`, `vehicle_profiles` |
| 2 | `V2__create_graph_core.sql` | `graph_versions`, `graph_nodes` (handoff approval & `high_congestion`), `graph_edges` (`min_width_m`, `width_m`, `has_steps`, `vehicle_allowed`, `pedestrian_allowed`) |
| 3 | `V3__create_landmarks_and_incidents.sql` | `landmarks` (composite node FK), `incidents` (authenticated `reported_by` & pin confirmation) |
| 4 | `V4__create_graph_localization.sql` | `graph_location_connections` (shared node/edge snapping & confirmation) |
| 5 | `V5__create_routing_tables.sql` | `route_plans` (separated internal settlement totals & optional city approach), `route_handoff_candidates`, `route_plan_segments` |
| 6 | `V6__create_emergency_responses.sql` | `emergency_responses` (composite `(incident_id, active_route_plan_id)` FK) |
| 7 | `V7__create_reports_and_evidence.sql` | `path_reports`, `report_evidence` |
| 8 | `V8__create_indexes_and_integrity_rules.sql` | GiST spatial indexes, singleton partial unique indexes, B-tree indexes, graph immutability triggers, route integrity triggers, and RLS enablement |

---

## 4. PostgreSQL ENUM Values

| ENUM Type | Allowed Values |
|---|---|
| `user_role` | `COMMUNITY_MEMBER`, `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER`, `MAP_ADMINISTRATOR` |
| `graph_version_status` | `DRAFT`, `ACTIVE`, `ARCHIVED` |
| `graph_node_type` | `JUNCTION`, `INTERSECTION`, `ENTRANCE`, `LANDMARK`, `HANDOFF`, `DEAD_END` |
| `verification_status` | `UNVERIFIED`, `VERIFIED`, `REJECTED` |
| `edge_type` | `MAIN_ROAD`, `INTERNAL_LANE`, `PEDESTRIAN_PASSAGE`, `STAIRS`, `ALLEY` |
| `directionality` | `BIDIRECTIONAL`, `FORWARD_ONLY`, `REVERSE_ONLY` |
| `edge_status` | `OPEN`, `BLOCKED`, `RESTRICTED`, `CLOSED` |
| `landmark_type` | `CLINIC`, `PHARMACY`, `TEMPLE`, `MOSQUE`, `CHURCH`, `SCHOOL`, `WATER_TAP`, `TOILET_BLOCK`, `SHOP`, `JUNCTION_MARKER`, `OTHER` |
| `incident_status` | `REPORTED`, `LOCALIZED`, `ROUTED`, `DISPATCHED`, `IN_PROGRESS`, `RESOLVED`, `CANCELLED` |
| `connection_target_type` | `NODE`, `EDGE` |
| `access_mode` | `VEHICLE`, `PEDESTRIAN` |
| `confirmation_status` | `UNCONFIRMED`, `CONFIRMED`, `OVERRIDDEN` |
| `route_plan_status` | `PENDING`, `CALCULATED`, `FAILED`, `SUPERSEDED` |
| `route_segment_mode` | `CITY_APPROACH`, `SETTLEMENT_VEHICLE`, `PEDESTRIAN` |
| `emergency_response_status` | `ASSIGNED`, `EN_ROUTE_VEHICLE`, `AT_HANDOFF`, `EN_ROUTE_PEDESTRIAN`, `ON_SCENE`, `COMPLETED`, `CANCELLED` |
| `path_report_type` | `BLOCKED_PATH`, `DEAD_END`, `WIDTH_RESTRICTION`, `STAIRS_OBSTRUCTION`, `SURFACE_HAZARD`, `NEW_PATH`, `OTHER` |
| `path_report_status` | `PENDING`, `VERIFIED`, `REJECTED`, `APPLIED` |

---

## 5. Tables & Column Definitions

### 1. `app_users` (`common.entity.AppUser`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `user_id` | `UUID` | NO | PK, FK -> `auth.users(id)` ON DELETE CASCADE |
| `full_name` | `VARCHAR(150)` | NO | |
| `phone_number` | `VARCHAR(30)` | YES | Responder/user contact only |
| `role` | `user_role` | NO | |
| `is_active` | `BOOLEAN` | NO | Default `TRUE` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 2. `vehicle_profiles` (`vehicle.entity.VehicleProfile`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK, default `gen_random_uuid()` |
| `name` | `VARCHAR(100)` | NO | UNIQUE |
| `width_meters` | `NUMERIC(5,2)` | NO | `> 0`; compared directly with `graph_edges.min_width_m` |
| `max_slope_percent` | `NUMERIC(5,2)` | YES | `>= 0` if non-null |
| `default_speed_mps` | `NUMERIC(5,2)` | NO | Default `5.50`, `> 0` |
| `description` | `TEXT` | YES | |
| `is_active` | `BOOLEAN` | NO | Default `TRUE` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 3. `graph_versions` (`graph.entity.GraphVersion`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `version_number` | `INTEGER` | NO | UNIQUE, `> 0` |
| `settlement_name` | `VARCHAR(120)` | NO | Default `'Dharavi'` |
| `city_name` | `VARCHAR(120)` | NO | Default `'Mumbai'` |
| `status` | `graph_version_status` | NO | Default `'DRAFT'`; partial unique index limits `ACTIVE` to 1 |
| `description` | `TEXT` | YES | |
| `created_by` / `published_by` | `UUID` | YES | FK -> `app_users(user_id)`; `published_by` required when published |
| `published_at` / `archived_at` | `TIMESTAMPTZ` | YES | Required on published / archived states |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 4. `graph_nodes` (`graph.entity.GraphNode`)
Edge connectivity via Java Dijkstra determines vehicle/pedestrian reachability. `graph_nodes` stores handoff approval and `high_congestion` (`T_handoff = 90 + (high_congestion ? 30 : 0)`).

| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK; `UNIQUE (graph_version_id, id)` |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` ON DELETE RESTRICT |
| `node_code` | `VARCHAR(80)` | NO | `UNIQUE (graph_version_id, node_code)` |
| `node_type` | `graph_node_type` | NO | |
| `geom` | `extensions.geometry(Point,4326)` | NO | SRID 4326, valid, GiST indexed |
| `is_handoff_allowed` | `BOOLEAN` | NO | Safety check: requires `VERIFIED`, admin, timestamp, and (`verified_road_width_m >= 3.50` OR `has_verified_junction_shoulder = TRUE`) |
| `handoff_verification_status` | `verification_status` | NO | Default `'UNVERIFIED'` |
| `handoff_verified_by` / `handoff_verified_at` | `UUID` / `TIMESTAMPTZ` | YES | Required when `VERIFIED` |
| `verified_road_width_m` | `NUMERIC(5,2)` | YES | `>= 0` if non-null |
| `has_verified_junction_shoulder` | `BOOLEAN` | NO | Default `FALSE` |
| `high_congestion` | `BOOLEAN` | NO | Default `FALSE` |
| `notes` | `TEXT` | YES | |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 5. `graph_edges` (`graph.entity.GraphEdge`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK; `UNIQUE (graph_version_id, id)` |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` ON DELETE RESTRICT |
| `edge_code` | `VARCHAR(80)` | NO | `UNIQUE (graph_version_id, edge_code)` |
| `source_node_id` / `target_node_id` | `UUID` | NO | Composite FKs -> `graph_nodes(graph_version_id, id)`; `source_node_id <> target_node_id` |
| `edge_type` | `edge_type` | NO | |
| `geom` | `extensions.geometry(LineString,4326)` | NO | SRID 4326, valid, `>= 2` points, GiST indexed |
| `length_m` | `NUMERIC(10,2)` | NO | `> 0` |
| `min_width_m` | `NUMERIC(5,2)` | YES | Minimum verified vehicle clearance; `> 0`; required when `vehicle_allowed = TRUE` |
| `width_m` | `NUMERIC(5,2)` | YES | Pedestrian width; `> 0`; nullable (unknown width uses conservative pedestrian cost) |
| `slope_percent` | `NUMERIC(5,2)` | YES | |
| `has_steps` | `BOOLEAN` | NO | Default `FALSE` |
| `vehicle_allowed` / `pedestrian_allowed` | `BOOLEAN` | NO | Defaults `FALSE` / `TRUE` |
| `directionality` | `directionality` | NO | Default `'BIDIRECTIONAL'` (`BIDIRECTIONAL`, `FORWARD_ONLY`, `REVERSE_ONLY`) |
| `status` | `edge_status` | NO | Default `'OPEN'` |
| `data_source` | `VARCHAR(100)` | YES | |
| `verified_by` / `verified_at` | `UUID` / `TIMESTAMPTZ` | YES | FK -> `app_users(user_id)` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 6. `landmarks` (`landmark.entity.Landmark`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK; `UNIQUE (graph_version_id, id)` |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` ON DELETE RESTRICT |
| `graph_node_id` | `UUID` | NO | Composite FK -> `graph_nodes(graph_version_id, id)` |
| `name` / `local_name` | `VARCHAR(150)` | NO / YES | |
| `landmark_type` | `landmark_type` | NO | |
| `geom` | `extensions.geometry(Point,4326)` | NO | SRID 4326, valid, GiST indexed |
| `description` | `TEXT` | YES | |
| `verification_status` | `verification_status` | NO | Default `'UNVERIFIED'` |
| `verified_by` / `verified_at` | `UUID` / `TIMESTAMPTZ` | YES | Required if `VERIFIED` |
| `is_active` | `BOOLEAN` | NO | Default `TRUE` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 7. `incidents` (`incident.entity.Incident`)
Stores authenticated community member incident reports (no patient names or medical records). Preserves `reported_location` separately from snapped graph coordinates.

| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `reported_by` | `UUID` | NO | FK -> `app_users(user_id)` |
| `reported_location` | `extensions.geometry(Point,4326)` | NO | SRID 4326, valid, GiST indexed |
| `nearest_landmark_id` | `UUID` | YES | FK -> `landmarks(id)` |
| `location_description` | `TEXT` | YES | |
| `severity` | `VARCHAR(30)` | NO | Default `'HIGH'` |
| `status` | `incident_status` | NO | Default `'REPORTED'` |
| `pin_confirmed` | `BOOLEAN` | NO | Default `FALSE` |
| `pin_confirmed_by` / `pin_confirmed_at` | `UUID` / `TIMESTAMPTZ` | YES | Both required when `pin_confirmed = TRUE` |
| `reported_at` / `resolved_at` | `TIMESTAMPTZ` | NO / YES | |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 8. `graph_location_connections` (`localization.entity.GraphLocationConnection`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK; `UNIQUE (graph_version_id, id)` |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` |
| `incident_id` | `UUID` | YES | FK -> `incidents(id)` ON DELETE CASCADE |
| `connection_target_type` | `connection_target_type` | NO | `NODE` or `EDGE` |
| `access_mode` | `access_mode` | NO | `VEHICLE` or `PEDESTRIAN` |
| `graph_node_id` | `UUID` | YES | Composite FK -> `graph_nodes(graph_version_id, id)` |
| `graph_edge_id` | `UUID` | YES | Composite FK -> `graph_edges(graph_version_id, id)` |
| `edge_fraction` | `NUMERIC(7,6)` | YES | Required in `[0, 1]` for `EDGE`; NULL for `NODE` |
| `snapped_location` | `extensions.geometry(Point,4326)` | NO | SRID 4326, valid, GiST indexed |
| `snap_distance_m` | `NUMERIC(10,2)` | NO | `>= 0` |
| `confirmation_status` | `confirmation_status` | NO | Default `'UNCONFIRMED'` |
| `confirmed_by` / `confirmed_at` | `UUID` / `TIMESTAMPTZ` | YES | Required when not `UNCONFIRMED` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 9. `route_plans` (`handoff.entity.RoutePlan`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK; `UNIQUE (graph_version_id, id)`; `UNIQUE (incident_id, id)` |
| `incident_id` | `UUID` | NO | FK -> `incidents(id)` ON DELETE CASCADE |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` |
| `vehicle_profile_id` | `UUID` | NO | FK -> `vehicle_profiles(id)` |
| `planned_by` | `UUID` | YES | FK -> `app_users(user_id)` |
| `vehicle_start_location` | `extensions.geometry(Point,4326)` | NO | SRID 4326, valid, GiST indexed |
| `vehicle_start_connection_id` | `UUID` | YES | Composite FK -> `graph_location_connections(graph_version_id, id)` (`VEHICLE`, confirmed) |
| `incident_connection_id` | `UUID` | YES | Composite FK -> `graph_location_connections(graph_version_id, id)` (`PEDESTRIAN`, confirmed, same `incident_id`) |
| `selected_handoff_node_id` | `UUID` | YES | Composite FK -> `graph_nodes(graph_version_id, id)` (approved & verified) |
| `route_status` | `route_plan_status` | NO | Default `'PENDING'` |
| `city_approach_provider` / `city_approach_geometry` | `VARCHAR(80)` / `LineString` | YES | Optional external routing; valid SRID 4326 `>= 2` pts, GiST indexed |
| `city_approach_distance_m` / `city_approach_time_s` | `NUMERIC(10,2)` / `INTEGER` | YES | Optional external routing; `>= 0` |
| `settlement_vehicle_distance_m` / `settlement_vehicle_time_s` | `NUMERIC(10,2)` / `INTEGER` | YES | Required when `CALCULATED`; `>= 0` |
| `handoff_time_s` | `INTEGER` | YES | Required when `CALCULATED`; `>= 0` |
| `pedestrian_distance_m` / `pedestrian_time_s` | `NUMERIC(10,2)` / `INTEGER` | YES | Required when `CALCULATED`; `>= 0` |
| `settlement_total_distance_m` / `settlement_total_time_s` | `NUMERIC(10,2)` / `INTEGER` | YES | Required when `CALCULATED`; equals sum of internal settlement legs + handoff |
| `end_to_end_distance_m` / `end_to_end_time_s` | `NUMERIC(10,2)` / `INTEGER` | YES | Optional; equals `city_approach_* + settlement_total_*` when city approach exists |
| `failure_reason` | `TEXT` | YES | |
| `calculated_at` / `created_at` / `updated_at` | `TIMESTAMPTZ` | YES / NO / NO | |

### 10. `route_handoff_candidates` (`handoff.entity.RouteHandoffCandidate`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `route_plan_id` | `UUID` | NO | Composite FK -> `route_plans(graph_version_id, id)` ON DELETE CASCADE |
| `graph_version_id` | `UUID` | NO | Part of composite FKs |
| `graph_node_id` | `UUID` | NO | Composite FK -> `graph_nodes(graph_version_id, id)`; `UNIQUE (route_plan_id, graph_node_id)` |
| `vehicle_distance_m` / `vehicle_time_s` | `NUMERIC(10,2)` / `INTEGER` | NO | `>= 0` |
| `handoff_penalty_s` | `INTEGER` | NO | `>= 0` (`90` or `120`) |
| `pedestrian_distance_m` / `pedestrian_time_s` | `NUMERIC(10,2)` / `INTEGER` | NO | `>= 0` |
| `total_cost_s` | `INTEGER` | NO | `= vehicle_time_s + handoff_penalty_s + pedestrian_time_s` |
| `candidate_rank` | `INTEGER` | NO | `> 0` |
| `is_selected` | `BOOLEAN` | NO | Default `FALSE`; partial unique index enforces max 1 `TRUE` per `route_plan_id` |
| `selection_reason` | `TEXT` | YES | |
| `created_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 11. `route_plan_segments` (`handoff.entity.RoutePlanSegment`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `route_plan_id` | `UUID` | NO | Composite FK -> `route_plans(graph_version_id, id)` ON DELETE CASCADE; `UNIQUE (route_plan_id, sequence_no)` |
| `graph_version_id` | `UUID` | NO | Part of composite FKs |
| `sequence_no` | `INTEGER` | NO | `> 0` |
| `segment_mode` | `route_segment_mode` | NO | |
| `graph_edge_id` | `UUID` | YES | Composite FK -> `graph_edges(graph_version_id, id)`; required unless `CITY_APPROACH` |
| `from_node_id` / `to_node_id` | `UUID` | YES | Composite FKs -> `graph_nodes(graph_version_id, id)` |
| `geometry_snapshot` | `extensions.geometry(LineString,4326)` | NO | SRID 4326, valid, `>= 2` pts, GiST indexed |
| `distance_m` / `estimated_time_s` | `NUMERIC(10,2)` / `INTEGER` | NO | `>= 0` |
| `instruction_text` | `TEXT` | YES | |
| `landmark_id` | `UUID` | YES | Composite FK -> `landmarks(graph_version_id, id)` |
| `created_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 12. `emergency_responses` (`response.entity.EmergencyResponse`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `incident_id` | `UUID` | NO | FK -> `incidents(id)` ON DELETE CASCADE |
| `active_route_plan_id` | `UUID` | YES | Composite FK -> `route_plans(incident_id, id)` |
| `vehicle_profile_id` | `UUID` | YES | FK -> `vehicle_profiles(id)` |
| `ambulance_driver_id` / `medical_responder_id` | `UUID` | YES | FK -> `app_users(user_id)` |
| `status` | `emergency_response_status` | NO | Default `'ASSIGNED'` |
| `dispatched_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |
| `arrived_at_handoff_at` / `arrived_on_scene_at` / `completed_at` | `TIMESTAMPTZ` | YES | |
| `notes` | `TEXT` | YES | |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 13. `path_reports` (`reports.entity.PathReport`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `reported_by` | `UUID` | NO | FK -> `app_users(user_id)` |
| `graph_version_id` | `UUID` | NO | FK -> `graph_versions(id)` |
| `graph_node_id` / `graph_edge_id` | `UUID` | YES | Composite FKs -> `graph_nodes`/`graph_edges`; at least one non-null |
| `report_type` | `path_report_type` | NO | |
| `description` | `TEXT` | NO | |
| `reported_location` | `extensions.geometry(Point,4326)` | YES | SRID 4326, valid, GiST indexed |
| `status` | `path_report_status` | NO | Default `'PENDING'` |
| `reviewed_by` / `reviewed_at` / `review_notes` | `UUID` / `TIMESTAMPTZ` / `TEXT` | YES | `reviewed_by` and `reviewed_at` required when not `PENDING` |
| `applied_in_graph_version_id` | `UUID` | YES | FK -> `graph_versions(id)`; required when `status = 'APPLIED'` |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

### 14. `report_evidence` (`reports.entity.ReportEvidence`)
| Column | Type | Nullable | Constraints / Notes |
|---|---|---|---|
| `id` | `UUID` | NO | PK |
| `path_report_id` | `UUID` | NO | FK -> `path_reports(id)` ON DELETE CASCADE |
| `uploaded_by` | `UUID` | YES | FK -> `app_users(user_id)` |
| `storage_path` | `TEXT` | NO | External object storage reference (no binary media in PostgreSQL) |
| `mime_type` | `VARCHAR(100)` | NO | |
| `file_size_bytes` | `BIGINT` | YES | `> 0` if non-null |
| `caption` | `TEXT` | YES | |
| `captured_at` | `TIMESTAMPTZ` | YES | |
| `created_at` | `TIMESTAMPTZ` | NO | Default `NOW()` |

---

## 6. Indexes & Integrity Rules (`V8`)

- **GiST Spatial Indexes (9):** `graph_nodes(geom)`, `graph_edges(geom)`, `landmarks(geom)`, `incidents(reported_location)`, `graph_location_connections(snapped_location)`, `route_plans(vehicle_start_location)`, `route_plans(city_approach_geometry)`, `route_plan_segments(geometry_snapshot)`, `path_reports(reported_location)`.
- **Partial Unique Indexes (2):** `uq_graph_versions_single_active` (`status = 'ACTIVE'`) and `uq_route_handoff_one_selected` (`is_selected = TRUE` per `route_plan_id`).
- **Operational B-tree Indexes:** Graph traversal (`graph_edges(graph_version_id, source_node_id)`, `(graph_version_id, target_node_id)`, `(graph_version_id, status, vehicle_allowed, pedestrian_allowed)`), handoff lookup (`graph_nodes`), landmarks, incidents, localization connections, route plans & segments (`graph_version_id`, `selected_handoff_node_id`, `vehicle_profile_id`, `graph_edge_id`, `landmark_id`), emergency responses (`incident_id`, `ambulance_driver_id`, `medical_responder_id`, `active_route_plan_id`), and path reports/evidence.
- **Triggers:**
  - `enforce_graph_version_immutability()`: freezes `graph_nodes`, `graph_edges`, and `landmarks` of `ACTIVE`/`ARCHIVED` versions, prevents `DRAFT -> ARCHIVED`, and freezes `id`, `version_number`, `settlement_name`, `city_name`, `description`, `created_by`, `created_at`, `published_by`, `published_at` during `ACTIVE -> ARCHIVED`.
  - `validate_route_plan_integrity()`: enforces `VEHICLE`/`PEDESTRIAN` connection `access_mode`, confirmed `confirmation_status`, `incident_id` alignment, and approved/verified `selected_handoff_node_id`.
  - `validate_handoff_candidate_agreement()` (`DEFERRABLE INITIALLY DEFERRED`): enforces agreement between `route_plans.selected_handoff_node_id` and `route_handoff_candidates.is_selected = TRUE`.

---

## 7. Known Limitations

- Live Supabase PostgreSQL/PostGIS integration tests (`PostgresDatabaseIntegrationTest`) require `RUN_POSTGRES_INTEGRATION_TESTS=true` and live database credentials; they are skipped when no database is available.
- Graph edge endpoint orientation relative to `source_node`/`target_node` coordinates is not currently validated. A Java graph-publication validator (planned, not yet implemented) is intended to check it using metric tolerance rather than rigid coordinate equality.

---

## 8. Deployment & Verification Status (Phase 3F)

*Recorded 2026-12-18 at Phase 3F closure.*

### 8.1 TEST Environment Deployment — Verified

| Item | Verified Result |
|---|---|
| Supabase project | `EMERGENCY-LAST-MILE-TEST` (isolated TEST project) |
| PostgreSQL version | 17.12 |
| PostGIS | Enabled in the `extensions` schema and verified (V1 prerequisite check passed) |
| Connection mode | Supabase Session Pooler, port `5432`, `sslmode=require` |
| Flyway migrations | `V1`–`V8` applied; all eight recorded in `flyway_schema_history` with `success = true` |
| Application tables | All 14 tables independently verified in the Supabase dashboard |
| `PostgresDatabaseIntegrationTest` | Passed against the live TEST database |
| Hibernate `ddl-auto=validate` | Passed (entity mappings match the migrated schema) |
| PostGIS spatial query | Passed (geography-cast metric distance) |
| Constraint & trigger checks | Passed (CHECK, composite FK, partial unique index, immutability trigger, route-integrity trigger, deferred handoff-agreement trigger on a valid route) |
| Maven regression suite (Phase 3F) | 14 tests, 0 failures, 0 errors, 0 skipped — `BUILD SUCCESS` |
| Maven regression suite (Phase 4A, 2026-12-18) | 166 tests, 0 failures, 0 errors, 0 skipped, including both live PostgreSQL integration test classes (`PostgresDatabaseIntegrationTest`, `PostgresUserProvisioningIntegrationTest`) |
| Production project (`EMERGENCY-LAST-MILE`) | **Not modified** |

Integration-test fixture rows are created inside a single rolled-back test transaction (negative checks use explicit JDBC savepoints), so by design no test data persists. Flyway schema changes and `flyway_schema_history` **do** persist in TEST; later runs apply only pending migrations.

### 8.2 Completion Boundaries

| Area | Status |
|---|---|
| Database schema (`V1`–`V8`) on TEST | **Deployed and verified** |
| Database schema on production | **Not deployed** — production was intentionally left untouched |
| Dharavi geographical graph data (nodes, edges, landmarks, handoff points) | **Not yet populated or validated** — schema verification does not validate any real-world graph data |
| Database security policies | **Unfinished** — RLS is enabled on all 14 tables with no policies (default-deny for PostgREST); role grants, the backend database role, and `flyway_schema_history` exposure have not been hardened |
| Application authentication & authorization | **Foundation implemented in Phase 4A** (after this Phase 3F record): Supabase JWT verification, provisioning, four-role authorization. Business endpoints are not yet built. See [authentication-and-authorization.md](../security/authentication-and-authorization.md) |

This verification establishes that the schema, constraints, triggers and PostGIS integration work on PostgreSQL 17 in Supabase. It does **not** establish that the application, its security model, its graph data, or the production database is ready.
