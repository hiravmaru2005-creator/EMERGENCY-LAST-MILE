package com.emergencylastmile.security;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestTemplate;

/**
 * Supabase Auth access-token verification using Nimbus (via Spring Security OAuth2 Resource Server).
 *
 * <ul>
 *   <li>Signature: verified against public keys fetched from the configured JWKS URI, selected by {@code kid}
 *       (supports key rotation; unknown {@code kid} triggers a JWKS refresh, then rejection).</li>
 *   <li>Algorithm: ES256 only. HS256 shared secrets, RS256, and unsigned ({@code alg=none}) tokens are rejected.</li>
 *   <li>Claims: {@code exp} required and not expired, {@code nbf} respected (60 s clock skew), exact {@code iss},
 *       {@code aud} contains the expected audience, {@code sub} is a UUID, and anonymous sessions
 *       ({@code is_anonymous = true}) are rejected.</li>
 * </ul>
 *
 * <p>No signing keys or secrets are embedded in code or configuration.
 */
@Configuration
public class SupabaseJwtDecoderConfig {

    static final String IS_ANONYMOUS_CLAIM = "is_anonymous";
    private static final Duration JWKS_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration JWKS_READ_TIMEOUT = Duration.ofSeconds(5);

    @Bean
    public JwtDecoder jwtDecoder(SupabaseJwtProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(JWKS_CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(JWKS_READ_TIMEOUT);

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwksUri())
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .restOperations(new RestTemplate(requestFactory))
                .build();
        decoder.setJwtValidator(supabaseTokenValidator(properties));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> supabaseTokenValidator(SupabaseJwtProperties properties) {
        String expectedAudience = properties.expectedAudience();
        return new DelegatingOAuth2TokenValidator<>(List.of(
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, exp -> exp != null),
                new JwtIssuerValidator(properties.issuerUri()),
                new JwtClaimValidator<Object>(JwtClaimNames.AUD,
                        aud -> aud instanceof Collection<?> audiences && audiences.contains(expectedAudience)),
                new JwtClaimValidator<Object>(JwtClaimNames.SUB, SupabaseJwtDecoderConfig::isUuid),
                new JwtClaimValidator<Object>(IS_ANONYMOUS_CLAIM, anonymous -> !Boolean.TRUE.equals(anonymous))));
    }

    private static boolean isUuid(Object subject) {
        if (!(subject instanceof String value) || value.isBlank()) {
            return false;
        }
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
