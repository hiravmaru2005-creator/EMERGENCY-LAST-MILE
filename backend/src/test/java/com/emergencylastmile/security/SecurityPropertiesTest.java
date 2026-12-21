package com.emergencylastmile.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Fail-fast validation of environment-backed security configuration. */
class SecurityPropertiesTest {

    private static final String ISSUER = "https://abcdefghijklmnopqrst.supabase.co/auth/v1";
    private static final String JWKS = "https://abcdefghijklmnopqrst.supabase.co/auth/v1/.well-known/jwks.json";

    @Test
    void validSupabaseConfigurationIsAccepted() {
        SupabaseJwtProperties properties = new SupabaseJwtProperties(" " + ISSUER + " ", JWKS, " authenticated ");

        assertThat(properties.issuerUri()).isEqualTo(ISSUER);
        assertThat(properties.expectedAudience()).isEqualTo("authenticated");
    }

    @Test
    void missingIssuerOrJwksFailsStartup() {
        assertThatThrownBy(() -> new SupabaseJwtProperties("", JWKS, "authenticated"))
                .hasMessageContaining("SUPABASE_ISSUER_URI");
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, null, "authenticated"))
                .hasMessageContaining("SUPABASE_JWKS_URI");
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, JWKS, " "))
                .hasMessageContaining("SUPABASE_EXPECTED_AUDIENCE");
    }

    @Test
    void insecureOrRelativeUrisAreRejected() {
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, "http://project.supabase.co/jwks.json", "a"))
                .hasMessageContaining("https");
        assertThatThrownBy(() -> new SupabaseJwtProperties("/auth/v1", JWKS, "a"))
                .hasMessageContaining("absolute");
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, "ftp://project.supabase.co/jwks.json", "a"))
                .hasMessageContaining("https");
    }

    @Test
    void plainHttpIsAllowedOnlyForLoopbackHosts() {
        assertThat(new SupabaseJwtProperties("http://127.0.0.1:54321/auth/v1",
                "http://localhost:54321/auth/v1/.well-known/jwks.json", "authenticated").jwksUri())
                .startsWith("http://localhost");
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, "http://10.0.0.5/jwks.json", "a"))
                .hasMessageContaining("https");
        assertThatThrownBy(() -> new SupabaseJwtProperties(ISSUER, "http://localhost.evil.example/jwks.json", "a"))
                .hasMessageContaining("https");
    }

    @Test
    void corsOriginsMustBeExactOrigins() {
        assertThat(new CorsProperties(List.of("http://localhost:5173", " ", "https://app.example.org"))
                .allowedOrigins()).containsExactly("http://localhost:5173", "https://app.example.org");
        assertThat(new CorsProperties(null).allowedOrigins()).isEmpty();

        assertThatThrownBy(() -> new CorsProperties(List.of("*"))).hasMessageContaining("wildcards");
        assertThatThrownBy(() -> new CorsProperties(List.of("https://*.vercel.app"))).hasMessageContaining("wildcards");
        assertThatThrownBy(() -> new CorsProperties(List.of("https://app.example.org/path")))
                .hasMessageContaining("exact origins");
        assertThatThrownBy(() -> new CorsProperties(List.of("app.example.org"))).hasMessageContaining("exact origins");
    }
}
