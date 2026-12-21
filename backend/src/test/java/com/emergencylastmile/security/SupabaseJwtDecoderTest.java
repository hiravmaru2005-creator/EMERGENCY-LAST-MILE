package com.emergencylastmile.security;

import static com.emergencylastmile.security.support.TestJwtSupport.HMAC_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.PRIMARY_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.PUBLISHED_RSA_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.ROTATED_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.UNPUBLISHED_EC_KEY;
import static com.emergencylastmile.security.support.TestJwtSupport.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.emergencylastmile.security.support.TestJwtSupport;
import com.nimbusds.jose.JWSAlgorithm;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Pins each rejection to its intended verification rule by decoding directly with the production decoder (the HTTP
 * layer deliberately returns one generic {@code INVALID_TOKEN} message, so the reason is asserted here).
 */
class SupabaseJwtDecoderTest {

    private final JwtDecoder decoder = new SupabaseJwtDecoderConfig().jwtDecoder(new SupabaseJwtProperties(
            TestJwtSupport.ISSUER, TestJwtSupport.jwksUri(), TestJwtSupport.AUDIENCE));
    private final UUID subject = UUID.randomUUID();

    @Test
    void acceptsValidTokensFromCurrentAndRotatedKeys() {
        Jwt jwt = decoder.decode(TestJwtSupport.validToken(subject));
        assertThat(jwt.getSubject()).isEqualTo(subject.toString());
        assertThat(jwt.getHeaders()).containsEntry("alg", "ES256").containsEntry("kid", PRIMARY_KEY.getKeyID());

        Jwt rotated = decoder.decode(token(subject).signedWith(ROTATED_KEY, JWSAlgorithm.ES256).build());
        assertThat(rotated.getHeaders()).containsEntry("kid", ROTATED_KEY.getKeyID());
    }

    @Test
    void rejectsForTheIntendedReason() {
        Instant now = Instant.now();
        expectRejected(token(subject).signedWith(UNPUBLISHED_EC_KEY, JWSAlgorithm.ES256)
                .keyId(PRIMARY_KEY.getKeyID()).build(), "Invalid signature");
        expectRejected(token(subject).signedWith(UNPUBLISHED_EC_KEY, JWSAlgorithm.ES256).build(),
                "no matching key(s) found");
        expectRejected(token(subject).signedWith(PUBLISHED_RSA_KEY, JWSAlgorithm.RS256).build(),
                "Another algorithm expected");
        expectRejected(token(subject).signedWith(HMAC_KEY, JWSAlgorithm.HS256).keyId(PRIMARY_KEY.getKeyID()).build(),
                "Another algorithm expected");
        expectRejected(token(subject).unsigned().build(), "Unsupported algorithm of none");
        expectRejected("aaa.bbb.ccc", "Malformed token");
        expectRejected(token(subject).issuer("https://other.supabase.invalid/auth/v1").build(), "iss claim is not valid");
        expectRejected(token(subject).without("iss").build(), "iss claim is not valid");
        expectRejected(token(subject).audience("anon").build(), "aud claim is not valid");
        expectRejected(token(subject).without("aud").build(), "aud claim is not valid");
        expectRejected(token(subject).issuedAt(now.minusSeconds(3600)).expiresAt(now.minusSeconds(300)).build(),
                "Jwt expired at");
        expectRejected(token(subject).without("exp").build(), "exp claim is not valid");
        expectRejected(token(subject).notBefore(now.plusSeconds(300)).build(), "Jwt used before");
        expectRejected(token(subject).without("sub").build(), "sub claim is not valid");
        expectRejected(token(subject).subject("not-a-uuid").build(), "sub claim is not valid");
        expectRejected(token(subject).claim("is_anonymous", true).build(), "is_anonymous claim is not valid");
    }

    private void expectRejected(String token, String reason) {
        assertThatThrownBy(() -> decoder.decode(token))
                .isInstanceOf(BadJwtException.class)
                .hasMessageContaining(reason);
    }
}
