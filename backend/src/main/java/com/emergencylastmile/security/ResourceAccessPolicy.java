package com.emergencylastmile.security;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.response.entity.EmergencyResponse;
import com.emergencylastmile.response.entity.EmergencyResponseStatus;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Resource-level ownership and assignment rules, to be called by backend services for every incident and emergency
 * response operation. Role permissions alone are never sufficient: identity is always compared against the trusted
 * owner/assignee stored on the record, so changing a UUID in a URL or request body cannot grant access.
 */
@Component
public class ResourceAccessPolicy {

    /** Statuses an assigned ambulance driver may set (vehicle leg). */
    public static final Set<EmergencyResponseStatus> VEHICLE_LEG_STATUSES =
            Set.copyOf(EnumSet.of(EmergencyResponseStatus.EN_ROUTE_VEHICLE, EmergencyResponseStatus.AT_HANDOFF));

    /** Statuses an assigned medical responder may set (pedestrian leg). */
    public static final Set<EmergencyResponseStatus> PEDESTRIAN_LEG_STATUSES = Set.copyOf(EnumSet.of(
            EmergencyResponseStatus.EN_ROUTE_PEDESTRIAN,
            EmergencyResponseStatus.ON_SCENE,
            EmergencyResponseStatus.COMPLETED));

    /** Statuses reserved for the Map Administrator (assignment and cancellation). */
    public static final Set<EmergencyResponseStatus> ADMINISTRATOR_STATUSES =
            Set.copyOf(EnumSet.of(EmergencyResponseStatus.ASSIGNED, EmergencyResponseStatus.CANCELLED));

    private static final Set<EmergencyResponseStatus> TERMINAL_STATUSES =
            Set.copyOf(EnumSet.of(EmergencyResponseStatus.COMPLETED, EmergencyResponseStatus.CANCELLED));

    public boolean canReadIncident(AuthenticatedUser user, Incident incident) {
        if (user.hasPermission(Permission.INCIDENT_READ_ALL)) {
            return true;
        }
        return user.hasPermission(Permission.INCIDENT_READ_OWN) && isSameUser(incident.getReportedBy(), user.userId());
    }

    public boolean canReadEmergencyResponse(AuthenticatedUser user, EmergencyResponse response) {
        if (user.hasPermission(Permission.EMERGENCY_RESPONSE_READ_ALL)) {
            return true;
        }
        return user.hasPermission(Permission.EMERGENCY_RESPONSE_READ_ASSIGNED) && isAssignedCrewMember(user, response);
    }

    public boolean canReadVehicleRoute(AuthenticatedUser user, EmergencyResponse response) {
        if (user.hasPermission(Permission.EMERGENCY_RESPONSE_READ_ALL)) {
            return true;
        }
        return user.hasPermission(Permission.ROUTE_VEHICLE_READ_ASSIGNED) && isAssignedDriver(user, response);
    }

    public boolean canReadPedestrianRoute(AuthenticatedUser user, EmergencyResponse response) {
        if (user.hasPermission(Permission.EMERGENCY_RESPONSE_READ_ALL)) {
            return true;
        }
        return user.hasPermission(Permission.ROUTE_PEDESTRIAN_READ_ASSIGNED) && isAssignedResponder(user, response);
    }

    /**
     * Whether {@code user} may move {@code response} to {@code targetStatus}. Only the role-and-assignment boundary
     * is decided here; full transition ordering belongs to the future response service.
     */
    public boolean canSetResponseStatus(AuthenticatedUser user, EmergencyResponse response,
            EmergencyResponseStatus targetStatus) {
        if (targetStatus == null || TERMINAL_STATUSES.contains(response.getStatus())) {
            return false;
        }
        if (VEHICLE_LEG_STATUSES.contains(targetStatus)) {
            return user.hasPermission(Permission.RESPONSE_STATUS_UPDATE_VEHICLE_LEG) && isAssignedDriver(user, response);
        }
        if (PEDESTRIAN_LEG_STATUSES.contains(targetStatus)) {
            return user.hasPermission(Permission.RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG)
                    && isAssignedResponder(user, response);
        }
        if (ADMINISTRATOR_STATUSES.contains(targetStatus)) {
            return user.hasPermission(Permission.EMERGENCY_TEAM_ASSIGN);
        }
        return false;
    }

    public boolean isAssignedCrewMember(AuthenticatedUser user, EmergencyResponse response) {
        return isAssignedDriver(user, response) || isAssignedResponder(user, response);
    }

    public boolean isAssignedDriver(AuthenticatedUser user, EmergencyResponse response) {
        return user.hasRole(UserRole.AMBULANCE_DRIVER) && isSameUser(response.getAmbulanceDriver(), user.userId());
    }

    public boolean isAssignedResponder(AuthenticatedUser user, EmergencyResponse response) {
        return user.hasRole(UserRole.MEDICAL_RESPONDER) && isSameUser(response.getMedicalResponder(), user.userId());
    }

    private static boolean isSameUser(AppUser recordUser, UUID callerId) {
        // getUserId() on a lazy proxy returns the identifier without initializing the association.
        return recordUser != null && recordUser.getUserId() != null && recordUser.getUserId().equals(callerId);
    }
}
