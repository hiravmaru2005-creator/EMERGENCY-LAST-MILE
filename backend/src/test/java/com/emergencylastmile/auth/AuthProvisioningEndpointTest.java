package com.emergencylastmile.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.security.support.AbstractSecurityWebMvcTest;
import com.emergencylastmile.security.support.TestJwtSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * {@code POST /api/v1/auth/provision} and {@code GET /api/v1/auth/me}. The repository mock is backed by an in-memory
 * store with the same create-if-absent semantics as {@code INSERT ... ON CONFLICT (user_id) DO NOTHING} and a
 * hard-coded COMMUNITY_MEMBER role.
 */
class AuthProvisioningEndpointTest extends AbstractSecurityWebMvcTest {

    private static final String PROVISION = "/api/v1/auth/provision";
    private static final String ME = "/api/v1/auth/me";
    private static final Set<String> PROFILE_FIELDS =
            Set.of("userId", "fullName", "phoneNumber", "role", "active", "createdAt");

    private final Map<UUID, AppUser> profiles = new ConcurrentHashMap<>();
    private final UUID subject = UUID.randomUUID();

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void inMemoryProfiles() {
        given(appUserRepository.findById(any(UUID.class)))
                .willAnswer(invocation -> Optional.ofNullable(profiles.get(invocation.<UUID>getArgument(0))));
        given(appUserRepository.insertCommunityMemberIfAbsent(any(UUID.class), anyString(), any()))
                .willAnswer(invocation -> {
                    UUID id = invocation.getArgument(0);
                    AppUser created = profile(id, UserRole.COMMUNITY_MEMBER, true);
                    created.setFullName(invocation.getArgument(1));
                    created.setPhoneNumber(invocation.getArgument(2));
                    return profiles.putIfAbsent(id, created) == null ? 1 : 0;
                });
    }

    @Test
    void unprovisionedUserCanReachProvisioningAndReceivesCommunityMember() throws Exception {
        MvcResult result = mvc.perform(provision(subject, "{\"fullName\":\"  Asha Patel \",\"phoneNumber\":\"+91 98200 00000\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(subject.toString()))
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"))
                .andExpect(jsonPath("$.fullName").value("Asha Patel"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();

        verify(appUserRepository).insertCommunityMemberIfAbsent(subject, "Asha Patel", "+91 98200 00000");
        assertSafeProfileBody(result);
    }

    @Test
    void existingUserReceivesExistingRoleUnchanged() throws Exception {
        profiles.put(subject, profile(subject, UserRole.MAP_ADMINISTRATOR, true));

        mvc.perform(provision(subject, "{\"fullName\":\"Someone Else\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MAP_ADMINISTRATOR"))
                .andExpect(jsonPath("$.fullName").value("Test MAP_ADMINISTRATOR"));

        verify(appUserRepository, never()).insertCommunityMemberIfAbsent(any(), any(), any());
        assertThat(profiles.get(subject).getRole()).isEqualTo(UserRole.MAP_ADMINISTRATOR);
    }

    @Test
    void existingUserMayProvisionWithoutBody() throws Exception {
        profiles.put(subject, profile(subject, UserRole.AMBULANCE_DRIVER, true));

        mvc.perform(post(PROVISION).header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(subject))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("AMBULANCE_DRIVER"));
    }

    @Test
    void repeatedProvisioningIsIdempotent() throws Exception {
        String body = "{\"fullName\":\"Ravi Kumar\"}";

        mvc.perform(provision(subject, body)).andExpect(status().isCreated());
        mvc.perform(provision(subject, body)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"));
        mvc.perform(provision(subject, "{\"fullName\":\"Different Name\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ravi Kumar"));

        assertThat(profiles).hasSize(1);
        verify(appUserRepository, times(1)).insertCommunityMemberIfAbsent(any(), any(), any());
    }

    @Test
    void clientSuppliedAdministratorRoleIsRejectedAndNeverApplied() throws Exception {
        mvc.perform(provision(subject, "{\"fullName\":\"Mallory\",\"role\":\"MAP_ADMINISTRATOR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FIELDS"));

        verify(appUserRepository, never()).insertCommunityMemberIfAbsent(any(), any(), any());
        assertThat(profiles).isEmpty();
    }

    @Test
    void roleClaimsInsideTheJwtDoNotInfluenceProvisionedRole() throws Exception {
        String token = TestJwtSupport.token(subject)
                .claim("role", "MAP_ADMINISTRATOR")
                .claim("app_role", "MAP_ADMINISTRATOR")
                .claim("user_metadata", Map.of("role", "MAP_ADMINISTRATOR"))
                .claim("app_metadata", Map.of("role", "MAP_ADMINISTRATOR"))
                .build();

        mvc.perform(post(PROVISION).header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Mallory\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"));
    }

    @Test
    void clientCannotProvisionAnotherUsersProfile() throws Exception {
        UUID victim = UUID.randomUUID();
        for (String field : new String[] {"userId", "user_id", "id", "sub"}) {
            mvc.perform(provision(subject, "{\"fullName\":\"Mallory\",\"" + field + "\":\"" + victim + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("UNSUPPORTED_FIELDS"));
        }

        // A valid request is always keyed by the verified JWT subject, never by anything else.
        mvc.perform(provision(subject, "{\"fullName\":\"Mallory\"}")).andExpect(status().isCreated());
        verify(appUserRepository, never()).insertCommunityMemberIfAbsent(eq(victim), any(), any());
        verify(appUserRepository).insertCommunityMemberIfAbsent(eq(subject), eq("Mallory"), isNull());
        assertThat(profiles).containsOnlyKeys(subject);
    }

    @Test
    void newProfileRequiresFullName() throws Exception {
        mvc.perform(provision(subject, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FULL_NAME_REQUIRED"));
        mvc.perform(post(PROVISION).header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(subject))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FULL_NAME_REQUIRED"));
        assertThat(profiles).isEmpty();
    }

    @Test
    void invalidProfileFieldsAreRejected() throws Exception {
        mvc.perform(provision(subject, "{\"fullName\":\"Asha\",\"phoneNumber\":\"call me\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(provision(subject, "{\"fullName\":\"" + "x".repeat(151) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(provision(subject, "{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        assertThat(profiles).isEmpty();
    }

    @Test
    void identityMissingFromSupabaseAuthIsRejected() throws Exception {
        given(appUserRepository.insertCommunityMemberIfAbsent(any(UUID.class), anyString(), any()))
                .willThrow(new DataIntegrityViolationException("fk",
                        new SQLException("insert or update violates foreign key constraint", "23503")));

        mvc.perform(provision(subject, "{\"fullName\":\"Ghost\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_USER_NOT_FOUND"));
    }

    @Test
    void provisioningRequiresValidToken() throws Exception {
        mvc.perform(post(PROVISION).contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Anon\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(post(PROVISION).header(HttpHeaders.AUTHORIZATION, bearer("forged.token.value"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Anon\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        assertThat(profiles).isEmpty();
    }

    @Test
    void currentUserEndpointReportsProvisioningState() throws Exception {
        String token = TestJwtSupport.validToken(subject);

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_PROVISIONED"));

        mvc.perform(provision(subject, "{\"fullName\":\"Asha Patel\"}")).andExpect(status().isCreated());

        MvcResult result = mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(subject.toString()))
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"))
                .andReturn();
        assertSafeProfileBody(result);
    }

    @Test
    void unprovisionedUserCannotAccessProtectedApplicationEndpoints() throws Exception {
        mvc.perform(get("/api/v1/test-probe/any-role")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(subject))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_PROVISIONED"));
        mvc.perform(get("/api/v1/test-probe/permissions/INCIDENT_CREATE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(subject))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_PROVISIONED"));
    }

    private MockHttpServletRequestBuilder provision(UUID tokenSubject, String json) {
        return post(PROVISION)
                .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(tokenSubject)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private void assertSafeProfileBody(MvcResult result) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        Set<String> fields = new java.util.HashSet<>();
        body.fieldNames().forEachRemaining(fields::add);
        assertThat(fields).isEqualTo(PROFILE_FIELDS);
    }
}
