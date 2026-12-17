-- V1: Prerequisite PostGIS verification, PostgreSQL ENUM types, and identity/vehicle tables

DO $$
DECLARE
    v_postgis_schema TEXT;
BEGIN
    SELECT n.nspname
    INTO v_postgis_schema
    FROM pg_extension e
    JOIN pg_namespace n ON n.oid = e.extnamespace
    WHERE e.extname = 'postgis';

    IF v_postgis_schema IS NULL THEN
        RAISE EXCEPTION 'PostGIS extension is required but not installed. Enable PostGIS in the "extensions" schema before running migrations.';
    END IF;

    IF v_postgis_schema <> 'extensions' THEN
        RAISE EXCEPTION 'PostGIS extension must be installed in schema "extensions", but was found in schema "%".', v_postgis_schema;
    END IF;
END $$;

-- Application ENUM types
CREATE TYPE user_role AS ENUM (
    'COMMUNITY_MEMBER',
    'AMBULANCE_DRIVER',
    'MEDICAL_RESPONDER',
    'MAP_ADMINISTRATOR'
);

CREATE TYPE graph_version_status AS ENUM (
    'DRAFT',
    'ACTIVE',
    'ARCHIVED'
);

CREATE TYPE graph_node_type AS ENUM (
    'JUNCTION',
    'INTERSECTION',
    'ENTRANCE',
    'LANDMARK',
    'HANDOFF',
    'DEAD_END'
);

CREATE TYPE verification_status AS ENUM (
    'UNVERIFIED',
    'VERIFIED',
    'REJECTED'
);

CREATE TYPE edge_type AS ENUM (
    'MAIN_ROAD',
    'INTERNAL_LANE',
    'PEDESTRIAN_PASSAGE',
    'STAIRS',
    'ALLEY'
);

CREATE TYPE directionality AS ENUM (
    'BIDIRECTIONAL',
    'FORWARD_ONLY',
    'REVERSE_ONLY'
);

CREATE TYPE edge_status AS ENUM (
    'OPEN',
    'BLOCKED',
    'RESTRICTED',
    'CLOSED'
);

CREATE TYPE landmark_type AS ENUM (
    'CLINIC',
    'PHARMACY',
    'TEMPLE',
    'MOSQUE',
    'CHURCH',
    'SCHOOL',
    'WATER_TAP',
    'TOILET_BLOCK',
    'SHOP',
    'JUNCTION_MARKER',
    'OTHER'
);

CREATE TYPE incident_status AS ENUM (
    'REPORTED',
    'LOCALIZED',
    'ROUTED',
    'DISPATCHED',
    'IN_PROGRESS',
    'RESOLVED',
    'CANCELLED'
);

CREATE TYPE connection_target_type AS ENUM (
    'NODE',
    'EDGE'
);

CREATE TYPE access_mode AS ENUM (
    'VEHICLE',
    'PEDESTRIAN'
);

CREATE TYPE confirmation_status AS ENUM (
    'UNCONFIRMED',
    'CONFIRMED',
    'OVERRIDDEN'
);

CREATE TYPE route_plan_status AS ENUM (
    'PENDING',
    'CALCULATED',
    'FAILED',
    'SUPERSEDED'
);

CREATE TYPE route_segment_mode AS ENUM (
    'CITY_APPROACH',
    'SETTLEMENT_VEHICLE',
    'PEDESTRIAN'
);

CREATE TYPE emergency_response_status AS ENUM (
    'ASSIGNED',
    'EN_ROUTE_VEHICLE',
    'AT_HANDOFF',
    'EN_ROUTE_PEDESTRIAN',
    'ON_SCENE',
    'COMPLETED',
    'CANCELLED'
);

CREATE TYPE path_report_type AS ENUM (
    'BLOCKED_PATH',
    'DEAD_END',
    'WIDTH_RESTRICTION',
    'STAIRS_OBSTRUCTION',
    'SURFACE_HAZARD',
    'NEW_PATH',
    'OTHER'
);

CREATE TYPE path_report_status AS ENUM (
    'PENDING',
    'VERIFIED',
    'REJECTED',
    'APPLIED'
);

-- 1. app_users: Linked 1:1 with Supabase Auth users (auth.users.id); passwords are never stored here.
CREATE TABLE app_users (
    user_id      UUID PRIMARY KEY,
    full_name    VARCHAR(150) NOT NULL,
    phone_number VARCHAR(30),
    role         user_role NOT NULL,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_app_users_auth_user
        FOREIGN KEY (user_id) REFERENCES auth.users (id) ON DELETE CASCADE
);

-- 2. vehicle_profiles: Emergency vehicle width and default internal settlement speed (5.50 m/s default).
CREATE TABLE vehicle_profiles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name              VARCHAR(100) NOT NULL UNIQUE,
    width_meters      NUMERIC(5,2) NOT NULL,
    max_slope_percent NUMERIC(5,2),
    default_speed_mps NUMERIC(5,2) NOT NULL DEFAULT 5.50,
    description       TEXT,
    is_active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_vehicle_profiles_width_positive
        CHECK (width_meters > 0),
    CONSTRAINT chk_vehicle_profiles_slope_nonneg
        CHECK (max_slope_percent IS NULL OR max_slope_percent >= 0),
    CONSTRAINT chk_vehicle_profiles_speed_positive
        CHECK (default_speed_mps > 0)
);
