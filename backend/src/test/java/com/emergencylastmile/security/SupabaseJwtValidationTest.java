package com.emergencylastmile.security;

import static com.emergencylastmile.security.support.TestJwtSupport.HMAC_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.PRIMARY_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.PUBLISHED_RSA_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.ROTATED_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.UNPUBLISHED_EC_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.token;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.security.support.AbstractSecurityWebMvcTest;
import com.emergencylastmile.security.support.TestJwtSupport;
import com.nimbusds.jose.JWSAlgorithm;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Supabase access-token verification through the production decoder (remote JWKS over loopback HTTP, ES256 only,
 * issuer/audience/time/subject validators). Rejected tokens must yield JSON 401 {@code INVALID_TOKEN} and must never
 * reach the application-role lookup.
 */
class SupabaseJwtValidationTest extends AbstractSecurityWebMvcTest {

    private static final String ME = "/api/v1/auth/me";
    private final UUID subject = UUID.randomUUID();

    @Test
    void validEs256TokenIsAcceptedAndLoadsProfileBySubject() throws Exception {
        givenProfile(subject, UserRole.COMMUNITY_MEMBER, true);

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(TestJwtSupport.validToken(subject))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(subject.toString()))
                .andExpect(jsonPath("$.role").value("COMMUNITY_MEMBER"));
    }

    @Test
    void tokenSignedWithRotatedPublishedKeyIsAcceptedViaKidSelection() throws Exception {
        givenProfile(subject, UserRole.COMMUNITY_MEMBER, true);

        String rotated = token(subject).signedWith(ROTATED_KEY, JWSAlgorithm.ES256).build();

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(rotated))).andExpect(status().isOk());
    }

    @Test
    void audienceArrayContainingExpectedAudienceIsAccepted() throws Exception {
        givenProfile(subject, UserRole.COMMUNITY_MEMBER, true);

        String token = token(subject).audience(List.of("authenticated", "other-api")).build();

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());
    }

    @Test
    void invalidSignatureIsRejected() throws Exception {
        // Signed by an unpublished key while claiming the published primary kid.
        String forged = token(subject).signedWith(UNPUBLISHED_EC_KEY, JWSAlgorithm.ES256)
                .keyId(PRIMARY_KEY.getKeyID()).build();

        expectInvalidToken(forged);
    }

    @Test
    void tamperedPayloadIsRejected() throws Exception {
        String[] parts = TestJwtSupport.validToken(subject).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String tamperedPayload = payload.replace(subject.toString(), UUID.randomUUID().toString());
        String tampered = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(tamperedPayload.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        expectInvalidToken(tampered);
    }

    @Test
    void unknownKeyIdIsRejected() throws Exception {
        String token = token(subject).signedWith(UNPUBLISHED_EC_KEY, JWSAlgorithm.ES256).build();

        expectInvalidToken(token);
    }

    @Test
    void rs256IsRejectedEvenWhenItsKeyIsPublishedInJwks() throws Exception {
        String token = token(subject).signedWith(PUBLISHED_RSA_KEY, JWSAlgorithm.RS256).build();

        expectInvalidToken(token);
    }

    @Test
    void hs256SharedSecretTokenIsRejected() throws Exception {
        String token = token(subject).signedWith(HMAC_KEY, JWSAlgorithm.HS256).build();
        String tokenClaimingPrimaryKid = token(subject).signedWith(HMAC_KEY, JWSAlgorithm.HS256)
                .keyId(PRIMARY_KEY.getKeyID()).build();

        expectInvalidToken(token);
        expectInvalidToken(tokenClaimingPrimaryKid);
    }

    @Test
    void unsignedAlgNoneTokenIsRejected() throws Exception {
        expectInvalidToken(token(subject).unsigned().build());
    }

    @Test
    void incorrectIssuerIsRejected() throws Exception {
        expectInvalidToken(token(subject).issuer("https://other-project.supabase.invalid/auth/v1").build());
        expectInvalidToken(token(subject).issuer(TestJwtSupport.ISSUER + "/").build());
    }

    @Test
    void missingIssuerIsRejected() throws Exception {
        expectInvalidToken(token(subject).without("iss").build());
    }

    @Test
    void incorrectAudienceIsRejected() throws Exception {
        expectInvalidToken(token(subject).audience("anon").build());
        expectInvalidToken(token(subject).audience(List.of("service_role", "other-api")).build());
    }

    @Test
    void missingAudienceIsRejected() throws Exception {
        expectInvalidToken(token(subject).without("aud").build());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        // Realistic expired token: issued an hour ago, expired five minutes ago (beyond the 60 s clock skew).
        Instant now = Instant.now();
        expectInvalidToken(token(subject).issuedAt(now.minusSeconds(3600)).expiresAt(now.minusSeconds(300)).build());
    }

    @Test
    void tokenWithoutExpirationIsRejected() throws Exception {
        expectInvalidToken(token(subject).without("exp").build());
    }

    @Test
    void notYetValidTokenIsRejected() throws Exception {
        expectInvalidToken(token(subject).notBefore(Instant.now().plusSeconds(300)).build());
    }

    @Test
    void missingSubjectIsRejected() throws Exception {
        expectInvalidToken(token(subject).without("sub").build());
    }

    @Test
    void nonUuidSubjectIsRejected() throws Exception {
        expectInvalidToken(token(subject).subject("not-a-uuid").build());
        expectInvalidToken(token(subject).subject("").build());
    }

    @Test
    void anonymousSupabaseSessionIsRejected() throws Exception {
        expectInvalidToken(token(subject).claim("is_anonymous", true).build());
    }

    @Test
    void malformedTokensAreRejected() throws Exception {
        expectInvalidToken("not-a-jwt");
        expectInvalidToken("aaa.bbb.ccc");
        expectInvalidToken(TestJwtSupport.validToken(subject).substring(0, 40));

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void missingTokenRequiresAuthentication() throws Exception {
        mvc.perform(get(ME))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void nonBearerSchemesAndQueryParameterTokensAreNotAccepted() throws Exception {
        String valid = TestJwtSupport.validToken(subject);

        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(get(ME).param("access_token", valid))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        verify(appUserRepository, never()).findById(any());
    }

    private void expectInvalidToken(String token) throws Exception {
        ResultActions result = mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(token)));
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.path").value(ME));
        // A rejected token never reaches the application-role lookup.
        verify(appUserRepository, never()).findById(any());
    }
}
