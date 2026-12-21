package com.emergencylastmile.security;

/**
 * Fine-grained application permissions derived from the trusted {@code app_users.role} value.
 *
 * <p>Granted as authorities named {@code PERM_<NAME>}, for use in
 * {@code @PreAuthorize("hasAuthority('PERM_<NAME>')")}. Resource-level ownership and assignment checks are
 * additionally enforced by {@link ResourceAccessPolicy}.
 */
public enum Permission {
    INCIDENT_CREATE,
    INCIDENT_READ_OWN,
    INCIDENT_READ_ALL,
    PATH_REPORT_SUBMIT,
    PATH_REPORT_VERIFY,
    EMERGENCY_RESPONSE_READ_ASSIGNED,
    EMERGENCY_RESPONSE_READ_ALL,
    ROUTE_VEHICLE_READ_ASSIGNED,
    ROUTE_PEDESTRIAN_READ_ASSIGNED,
    RESPONSE_STATUS_UPDATE_VEHICLE_LEG,
    RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG,
    MAP_ADMINISTER,
    HANDOFF_APPROVE,
    GRAPH_VERSION_PUBLISH,
    EMERGENCY_RESPONSE_CREATE,
    EMERGENCY_TEAM_ASSIGN,
    ROUTE_PLANNING_INITIATE;

    public static final String AUTHORITY_PREFIX = "PERM_";

    public String authority() {
        return AUTHORITY_PREFIX + name();
    }
}
