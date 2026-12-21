package com.emergencylastmile.security;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Supabase Auth access-token verification settings, bound from environment-backed properties.
 *
 * <ul>
 *   <li>{@code app.security.supabase.issuer-uri} ({@code SUPABASE_ISSUER_URI}): exact {@code iss} claim, e.g.
 *       {@code https://<project-ref>.supabase.co/auth/v1}.</li>
 *   <li>{@code app.security.supabase.jwks-uri} ({@code SUPABASE_JWKS_URI}): public JWKS endpoint, e.g.
 *       {@code https://<project-ref>.supabase.co/auth/v1/.well-known/jwks.json}.</li>
 *   <li>{@code app.security.supabase.expected-audience} ({@code SUPABASE_EXPECTED_AUDIENCE}): required {@code aud}
 *       value; Supabase user access tokens use {@code authenticated}.</li>
 * </ul>
 *
 * <p>Startup fails if the issuer or JWKS URI is missing, relative, or not HTTPS (plain HTTP is accepted only for
 * loopback hosts, which are used by tests and the local Supabase CLI).
 */
@ConfigurationProperties(prefix = "app.security.supabase")
public record SupabaseJwtProperties(String issuerUri, String jwksUri, String expectedAudience) {

    public SupabaseJwtProperties {
        issuerUri = requireSecureUri("app.security.supabase.issuer-uri (SUPABASE_ISSUER_URI)", issuerUri);
        jwksUri = requireSecureUri("app.security.supabase.jwks-uri (SUPABASE_JWKS_URI)", jwksUri);
        if (expectedAudience == null || expectedAudience.isBlank()) {
            throw new IllegalArgumentException(
                    "app.security.supabase.expected-audience (SUPABASE_EXPECTED_AUDIENCE) must be configured");
        }
        expectedAudience = expectedAudience.trim();
    }

    private static String requireSecureUri(String property, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(property + " must be configured");
        }
        String trimmed = value.trim();
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException(property + " is not a valid URI", ex);
        }
        if (!uri.isAbsolute() || uri.getHost() == null) {
            throw new IllegalArgumentException(property + " must be an absolute URI with a host");
        }
        if ("https".equalsIgnoreCase(uri.getScheme())) {
            return trimmed;
        }
        if ("http".equalsIgnoreCase(uri.getScheme()) && isLoopback(uri.getHost())) {
            return trimmed;
        }
        throw new IllegalArgumentException(property + " must use https (plain http is allowed only for loopback hosts)");
    }

    private static boolean isLoopback(String host) {
        String normalized = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        if ("localhost".equalsIgnoreCase(normalized)) {
            return true;
        }
        // Only literal IP addresses are checked; no DNS lookup is performed for names.
        if (!normalized.matches("[0-9.]+") && !normalized.contains(":")) {
            return false;
        }
        try {
            return InetAddress.getByName(normalized).isLoopbackAddress();
        } catch (UnknownHostException ex) {
            return false;
        }
    }
}
