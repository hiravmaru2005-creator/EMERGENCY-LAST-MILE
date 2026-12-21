package com.emergencylastmile.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.security.support.AbstractSecurityWebMvcTest;
import com.emergencylastmile.security.support.TestJwtSupport;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Application-role authorization through the full filter chain and method security, for all four roles.
 * The expected matrix below is written independently of {@link ApplicationAuthorities} so that any change to the
 * production mapping must be reflected here deliberately.
 */
class RoleAuthorizationTest extends AbstractSecurityWebMvcTest {

    private static final Map<UserRole, Set<String>> EXPECTED_PERMISSIONS = new EnumMap<>(Map.of(
            UserRole.COMMUNITY_MEMBER, Set.of(
                    "INCIDENT_CREATE", "INCIDENT_READ_OWN", "PATH_REPORT_SUBMIT"),
            UserRole.AMBULANCE_DRIVER, Set.of(
                    "EMERGENCY_RESPONSE_READ_ASSIGNED", "ROUTE_VEHICLE_READ_ASSIGNED",
                    "RESPONSE_STATUS_UPDATE_VEHICLE_LEG"),
            UserRole.MEDICAL_RESPONDER, Set.of(
                    "EMERGENCY_RESPONSE_READ_ASSIGNED", "ROUTE_PEDESTRIAN_READ_ASSIGNED",
                    "RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG"),
            UserRole.MAP_ADMINISTRATOR, Set.of(
                    "INCIDENT_READ_ALL", "PATH_REPORT_VERIFY", "EMERGENCY_RESPONSE_READ_ALL", "MAP_ADMINISTER",
                    "HANDOFF_APPROVE", "GRAPH_VERSION_PUBLISH", "EMERGENCY_RESPONSE_CREATE",
                    "EMERGENCY_TEAM_ASSIGN", "ROUTE_PLANNING_INITIATE")));

    private static final Set<String> ADMINISTRATOR_ONLY = Set.of(
            "MAP_ADMINISTER", "PATH_REPORT_VERIFY", "HANDOFF_APPROVE", "GRAPH_VERSION_PUBLISH",
            "EMERGENCY_RESPONSE_CREATE", "EMERGENCY_TEAM_ASSIGN", "ROUTE_PLANNING_INITIATE",
            "INCIDENT_READ_ALL", "EMERGENCY_RESPONSE_READ_ALL");

    static Stream<Arguments> roleByPermission() {
        return Arrays.stream(UserRole.values()).flatMap(role -> Arrays.stream(Permission.values())
                .map(permission -> Arguments.of(role, permission.name(),
                        EXPECTED_PERMISSIONS.get(role).contains(permission.name()))));
    }

    @Test
    void expectedMatrixCoversExactlyTheProductionPermissions() {
        Set<String> production = Arrays.stream(Permission.values()).map(Enum::name).collect(Collectors.toSet());
        Set<String> expected = EXPECTED_PERMISSIONS.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        assertThat(expected).isEqualTo(production);
        for (UserRole role : UserRole.values()) {
            assertThat(ApplicationAuthorities.permissionsFor(role).stream().map(Enum::name))
                    .containsExactlyInAnyOrderElementsOf(EXPECTED_PERMISSIONS.get(role));
        }
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("roleByPermission")
    void eachRoleIsGrantedExactlyItsPermissions(UserRole role, String permission, boolean allowed) throws Exception {
        ResultActions result = probe(role, "/api/v1/test-probe/permissions/" + permission);
        if (allowed) {
            result.andExpect(status().isOk()).andExpect(jsonPath("$.granted").value(permission));
        } else {
            result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @ParameterizedTest
    @EnumSource(UserRole.class)
    void everyActiveProvisionedRoleCanReachApplicationEndpoints(UserRole role) throws Exception {
        probe(role, "/api/v1/test-probe/any-role")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role.name()));
    }

    @Test
    void communityMemberCannotAccessAdministratorFunctions() throws Exception {
        for (String permission : ADMINISTRATOR_ONLY) {
            probe(UserRole.COMMUNITY_MEMBER, "/api/v1/test-probe/permissions/" + permission)
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void ambulanceDriverCannotPerformMedicalResponderOnlyOperations() throws Exception {
        probe(UserRole.AMBULANCE_DRIVER, "/api/v1/test-probe/permissions/RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG")
                .andExpect(status().isForbidden());
        probe(UserRole.AMBULANCE_DRIVER, "/api/v1/test-probe/permissions/ROUTE_PEDESTRIAN_READ_ASSIGNED")
                .andExpect(status().isForbidden());
    }

    @Test
    void medicalResponderCannotPerformDriverOnlyOperations() throws Exception {
        probe(UserRole.MEDICAL_RESPONDER, "/api/v1/test-probe/permissions/RESPONSE_STATUS_UPDATE_VEHICLE_LEG")
                .andExpect(status().isForbidden());
        probe(UserRole.MEDICAL_RESPONDER, "/api/v1/test-probe/permissions/ROUTE_VEHICLE_READ_ASSIGNED")
                .andExpect(status().isForbidden());
    }

    @Test
    void neitherDriverNorResponderCanAssignTeamsCreateResponsesOrInitiateRoutePlanning() throws Exception {
        for (UserRole role : new UserRole[] {UserRole.AMBULANCE_DRIVER, UserRole.MEDICAL_RESPONDER}) {
            for (String permission : new String[] {
                    "EMERGENCY_TEAM_ASSIGN", "EMERGENCY_RESPONSE_CREATE", "ROUTE_PLANNING_INITIATE"}) {
                probe(role, "/api/v1/test-probe/permissions/" + permission).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void onlyMapAdministratorCanCreateAssignAndInitiateRoutePlanning() throws Exception {
        for (UserRole role : UserRole.values()) {
            for (String permission : new String[] {
                    "EMERGENCY_RESPONSE_CREATE", "EMERGENCY_TEAM_ASSIGN", "ROUTE_PLANNING_INITIATE"}) {
                ResultActions result = probe(role, "/api/v1/test-probe/permissions/" + permission);
                if (role == UserRole.MAP_ADMINISTRATOR) {
                    result.andExpect(status().isOk());
                } else {
                    result.andExpect(status().isForbidden());
                }
            }
        }
    }

    @Test
    void emergencyResponseTeamGroupCoversDriverAndResponderOnly() throws Exception {
        probe(UserRole.AMBULANCE_DRIVER, "/api/v1/test-probe/emergency-response-team").andExpect(status().isOk());
        probe(UserRole.MEDICAL_RESPONDER, "/api/v1/test-probe/emergency-response-team").andExpect(status().isOk());
        probe(UserRole.COMMUNITY_MEMBER, "/api/v1/test-probe/emergency-response-team")
                .andExpect(status().isForbidden());
        probe(UserRole.MAP_ADMINISTRATOR, "/api/v1/test-probe/emergency-response-team")
                .andExpect(status().isForbidden());
    }

    @Test
    void deactivatedUserLosesAllApplicationAccess() throws Exception {
        UUID userId = UUID.randomUUID();
        givenProfile(userId, UserRole.MAP_ADMINISTRATOR, false);
        String token = TestJwtSupport.validToken(userId);

        mvc.perform(get("/api/v1/test-probe/any-role").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
        mvc.perform(get("/api/v1/test-probe/permissions/EMERGENCY_TEAM_ASSIGN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    @Test
    void roleIsLoadedFromDatabaseNotFromSpoofedTokenClaims() throws Exception {
        UUID userId = UUID.randomUUID();
        givenProfile(userId, UserRole.COMMUNITY_MEMBER, true);
        String spoofed = TestJwtSupport.token(userId)
                .claim("role", "MAP_ADMINISTRATOR")
                .claim("app_role", "MAP_ADMINISTRATOR")
                .claim("authorities", java.util.List.of("ROLE_MAP_ADMINISTRATOR", "PERM_EMERGENCY_TEAM_ASSIGN"))
                .claim("scope", "PERM_EMERGENCY_TEAM_ASSIGN")
                .claim("user_metadata", Map.of("role", "MAP_ADMINISTRATOR"))
                .claim("app_metadata", Map.of("role", "MAP_ADMINISTRATOR"))
                .build();

        mvc.perform(get("/api/v1/test-probe/permissions/EMERGENCY_TEAM_ASSIGN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(spoofed)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/api/v1/test-probe/any-role").header(HttpHeaders.AUTHORIZATION, bearer(spoofed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"));
    }

    @Test
    void roleChangesTakeEffectOnTheNextRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = TestJwtSupport.validToken(userId);
        givenProfile(userId, UserRole.MAP_ADMINISTRATOR, true);
        mvc.perform(get("/api/v1/test-probe/permissions/GRAPH_VERSION_PUBLISH")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());

        givenProfile(userId, UserRole.COMMUNITY_MEMBER, true);
        mvc.perform(get("/api/v1/test-probe/permissions/GRAPH_VERSION_PUBLISH")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isForbidden());
    }

    @Test
    void healthIsPublicButOtherActuatorAndUnmappedPathsAreDenied() throws Exception {
        String adminToken = tokenFor(UserRole.MAP_ADMINISTRATOR);

        // Health is permitted without a token (the actuator itself is not part of this web slice, hence 404).
        mvc.perform(get("/actuator/health")).andExpect(status().isNotFound());

        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health/liveness").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/internal/anything").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/test-probe/any-role")).andExpect(status().isUnauthorized());
    }

    @Test
    void responsesDoNotCreateHttpSessions() throws Exception {
        mvc.perform(get("/api/v1/test-probe/any-role")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(UserRole.COMMUNITY_MEMBER))))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void corsAllowsOnlyConfiguredFrontendOrigins() throws Exception {
        mvc.perform(options("/api/v1/auth/me")
                        .header(HttpHeaders.ORIGIN, TestJwtSupport.ALLOWED_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, TestJwtSupport.ALLOWED_ORIGIN))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));

        mvc.perform(options("/api/v1/auth/me")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private ResultActions probe(UserRole role, String path) throws Exception {
        return mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(role))));
    }

    private String tokenFor(UserRole role) {
        UUID userId = UUID.randomUUID();
        givenProfile(userId, role, true);
        return TestJwtSupport.validToken(userId);
    }
}
