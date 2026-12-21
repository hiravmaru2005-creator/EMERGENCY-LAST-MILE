package com.emergencylastmile.security;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Frontend origins allowed to call the API cross-origin ({@code CORS_ALLOWED_ORIGINS}, comma-separated).
 *
 * <p>Each entry must be an exact {@code http(s)://host[:port]} origin. Wildcards and paths are rejected at startup.
 * An empty list allows no cross-origin browser access.
 */
@ConfigurationProperties(prefix = "app.security.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null
                ? List.of()
                : allowedOrigins.stream()
                        .filter(origin -> origin != null && !origin.isBlank())
                        .map(String::trim)
                        .map(CorsProperties::requireExactOrigin)
                        .toList();
    }

    private static String requireExactOrigin(String origin) {
        if (origin.contains("*")) {
            throw new IllegalArgumentException("CORS_ALLOWED_ORIGINS must not contain wildcards: " + origin);
        }
        URI uri;
        try {
            uri = new URI(origin);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("CORS_ALLOWED_ORIGINS contains an invalid origin: " + origin, ex);
        }
        boolean httpScheme = "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme());
        boolean bareOrigin = (uri.getPath() == null || uri.getPath().isEmpty())
                && uri.getQuery() == null && uri.getFragment() == null && uri.getUserInfo() == null;
        if (!httpScheme || uri.getHost() == null || !bareOrigin) {
            throw new IllegalArgumentException(
                    "CORS_ALLOWED_ORIGINS entries must be exact origins such as https://app.example.org: " + origin);
        }
        return origin;
    }
}
