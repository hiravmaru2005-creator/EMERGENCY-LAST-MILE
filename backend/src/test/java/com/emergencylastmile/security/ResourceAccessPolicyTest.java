package com.emergencylastmile.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.response.entity.EmergencyResponse;
import com.emergencylastmile.response.entity.EmergencyResponseStatus;
import java.util.EnumSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Ownership and assignment rules: role permissions alone never grant access to someone else's record. */
class ResourceAccessPolicyTest {

    private final ResourceAccessPolicy policy = new ResourceAccessPolicy();

    private final AuthenticatedUser reporter = user(UserRole.COMMUNITY_MEMBER);
    private final AuthenticatedUser otherCommunityMember = user(UserRole.COMMUNITY_MEMBER);
    private final AuthenticatedUser assignedDriver = user(UserRole.AMBULANCE_DRIVER);
    private final AuthenticatedUser otherDriver = user(UserRole.AMBULANCE_DRIVER);
    private final AuthenticatedUser assignedResponder = user(UserRole.MEDICAL_RESPONDER);
    private final AuthenticatedUser otherResponder = user(UserRole.MEDICAL_RESPONDER);
    private final AuthenticatedUser administrator = user(UserRole.MAP_ADMINISTRATOR);

    private final Incident incident = incidentReportedBy(reporter);
    private final EmergencyResponse response = response(EmergencyResponseStatus.ASSIGNED);

    @Test
    void incidentReadableOnlyByReporterAndAdministrator() {
        assertThat(policy.canReadIncident(reporter, incident)).isTrue();
        assertThat(policy.canReadIncident(administrator, incident)).isTrue();
        assertThat(policy.canReadIncident(otherCommunityMember, incident)).isFalse();
        assertThat(policy.canReadIncident(assignedDriver, incident)).isFalse();
        assertThat(policy.canReadIncident(assignedResponder, incident)).isFalse();
    }

    @Test
    void inactiveOrUnprovisionedOwnerCannotReadOwnIncident() {
        assertThat(policy.canReadIncident(new AuthenticatedUser(reporter.userId(), UserRole.COMMUNITY_MEMBER, false),
                incident)).isFalse();
        assertThat(policy.canReadIncident(AuthenticatedUser.unprovisioned(reporter.userId()), incident)).isFalse();
    }

    @Test
    void sameRoleWithDifferentUserIdNeverMatchesOwnership() {
        AuthenticatedUser impostor = new AuthenticatedUser(UUID.randomUUID(), UserRole.COMMUNITY_MEMBER, true);
        assertThat(policy.canReadIncident(impostor, incident)).isFalse();
        assertThat(policy.canReadIncident(reporter, incidentReportedBy(null))).isFalse();
    }

    @Test
    void emergencyResponseReadableOnlyByAssignedCrewAndAdministrator() {
        assertThat(policy.canReadEmergencyResponse(assignedDriver, response)).isTrue();
        assertThat(policy.canReadEmergencyResponse(assignedResponder, response)).isTrue();
        assertThat(policy.canReadEmergencyResponse(administrator, response)).isTrue();
        assertThat(policy.canReadEmergencyResponse(otherDriver, response)).isFalse();
        assertThat(policy.canReadEmergencyResponse(otherResponder, response)).isFalse();
        assertThat(policy.canReadEmergencyResponse(reporter, response)).isFalse();
    }

    @Test
    void assignmentRequiresMatchingSubrole() {
        // A driver placed in the medical_responder column must not gain responder rights, and vice versa.
        EmergencyResponse misassigned = new EmergencyResponse();
        misassigned.setStatus(EmergencyResponseStatus.ASSIGNED);
        misassigned.setAmbulanceDriver(appUser(assignedResponder));
        misassigned.setMedicalResponder(appUser(assignedDriver));

        assertThat(policy.isAssignedDriver(assignedResponder, misassigned)).isFalse();
        assertThat(policy.isAssignedResponder(assignedDriver, misassigned)).isFalse();
        assertThat(policy.canSetResponseStatus(assignedDriver, misassigned, EmergencyResponseStatus.ON_SCENE)).isFalse();
        assertThat(policy.canSetResponseStatus(assignedResponder, misassigned, EmergencyResponseStatus.AT_HANDOFF))
                .isFalse();
    }

    @Test
    void vehicleRouteVisibleToAssignedDriverAndAdministratorOnly() {
        assertThat(policy.canReadVehicleRoute(assignedDriver, response)).isTrue();
        assertThat(policy.canReadVehicleRoute(administrator, response)).isTrue();
        assertThat(policy.canReadVehicleRoute(assignedResponder, response)).isFalse();
        assertThat(policy.canReadVehicleRoute(otherDriver, response)).isFalse();
        assertThat(policy.canReadVehicleRoute(reporter, response)).isFalse();
    }

    @Test
    void pedestrianRouteVisibleToAssignedResponderAndAdministratorOnly() {
        assertThat(policy.canReadPedestrianRoute(assignedResponder, response)).isTrue();
        assertThat(policy.canReadPedestrianRoute(administrator, response)).isTrue();
        assertThat(policy.canReadPedestrianRoute(assignedDriver, response)).isFalse();
        assertThat(policy.canReadPedestrianRoute(otherResponder, response)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(EmergencyResponseStatus.class)
    void statusUpdatesFollowRoleLegAndAssignment(EmergencyResponseStatus target) {
        boolean vehicleLeg = EnumSet.of(EmergencyResponseStatus.EN_ROUTE_VEHICLE, EmergencyResponseStatus.AT_HANDOFF)
                .contains(target);
        boolean pedestrianLeg = EnumSet.of(EmergencyResponseStatus.EN_ROUTE_PEDESTRIAN,
                EmergencyResponseStatus.ON_SCENE, EmergencyResponseStatus.COMPLETED).contains(target);
        boolean administrative = EnumSet.of(EmergencyResponseStatus.ASSIGNED, EmergencyResponseStatus.CANCELLED)
                .contains(target);

        assertThat(policy.canSetResponseStatus(assignedDriver, response, target)).isEqualTo(vehicleLeg);
        assertThat(policy.canSetResponseStatus(assignedResponder, response, target)).isEqualTo(pedestrianLeg);
        assertThat(policy.canSetResponseStatus(administrator, response, target)).isEqualTo(administrative);
        assertThat(policy.canSetResponseStatus(otherDriver, response, target)).isFalse();
        assertThat(policy.canSetResponseStatus(otherResponder, response, target)).isFalse();
        assertThat(policy.canSetResponseStatus(reporter, response, target)).isFalse();
    }

    @Test
    void neitherDriverNorResponderCanAssignOrCancel() {
        for (AuthenticatedUser crew : new AuthenticatedUser[] {assignedDriver, assignedResponder}) {
            assertThat(policy.canSetResponseStatus(crew, response, EmergencyResponseStatus.ASSIGNED)).isFalse();
            assertThat(policy.canSetResponseStatus(crew, response, EmergencyResponseStatus.CANCELLED)).isFalse();
        }
    }

    @ParameterizedTest
    @EnumSource(value = EmergencyResponseStatus.class, names = {"COMPLETED", "CANCELLED"})
    void terminalResponsesCannotBeChangedByAnyone(EmergencyResponseStatus terminal) {
        EmergencyResponse closed = response(terminal);
        for (EmergencyResponseStatus target : EmergencyResponseStatus.values()) {
            assertThat(policy.canSetResponseStatus(assignedDriver, closed, target)).isFalse();
            assertThat(policy.canSetResponseStatus(assignedResponder, closed, target)).isFalse();
            assertThat(policy.canSetResponseStatus(administrator, closed, target)).isFalse();
        }
        assertThat(policy.canSetResponseStatus(administrator, response, null)).isFalse();
    }

    @Test
    void deactivatedCrewLosesAssignmentRights() {
        AuthenticatedUser inactiveDriver =
                new AuthenticatedUser(assignedDriver.userId(), UserRole.AMBULANCE_DRIVER, false);
        assertThat(policy.canReadEmergencyResponse(inactiveDriver, response)).isFalse();
        assertThat(policy.canSetResponseStatus(inactiveDriver, response, EmergencyResponseStatus.AT_HANDOFF)).isFalse();
    }

    private EmergencyResponse response(EmergencyResponseStatus status) {
        EmergencyResponse emergencyResponse = new EmergencyResponse();
        emergencyResponse.setIncident(incident);
        emergencyResponse.setStatus(status);
        emergencyResponse.setAmbulanceDriver(appUser(assignedDriver));
        emergencyResponse.setMedicalResponder(appUser(assignedResponder));
        return emergencyResponse;
    }

    private static Incident incidentReportedBy(AuthenticatedUser user) {
        Incident value = new Incident();
        value.setReportedBy(user == null ? null : appUser(user));
        return value;
    }

    private static AuthenticatedUser user(UserRole role) {
        return new AuthenticatedUser(UUID.randomUUID(), role, true);
    }

    private static AppUser appUser(AuthenticatedUser user) {
        AppUser appUser = new AppUser();
        appUser.setUserId(user.userId());
        appUser.setRole(user.role());
        appUser.setActive(true);
        return appUser;
    }
}
