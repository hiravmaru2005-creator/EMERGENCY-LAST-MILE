-- V6: Emergency response dispatch and responder status tracking

-- 12. emergency_responses: Operational assignment of driver and medical responder to an incident.
-- active_route_plan_id is constrained to the same incident_id via composite FK.
CREATE TABLE emergency_responses (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id            UUID NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    active_route_plan_id   UUID,
    vehicle_profile_id     UUID REFERENCES vehicle_profiles (id),
    ambulance_driver_id    UUID REFERENCES app_users (user_id),
    medical_responder_id   UUID REFERENCES app_users (user_id),
    status                 emergency_response_status NOT NULL DEFAULT 'ASSIGNED',
    dispatched_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    arrived_at_handoff_at  TIMESTAMPTZ,
    arrived_on_scene_at    TIMESTAMPTZ,
    completed_at           TIMESTAMPTZ,
    notes                  TEXT,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_emergency_responses_route_plan
        FOREIGN KEY (incident_id, active_route_plan_id) REFERENCES route_plans (incident_id, id)
);
