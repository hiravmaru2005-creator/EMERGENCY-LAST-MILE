package com.emergencylastmile.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * JSON 401 responses. Uses {@code INVALID_TOKEN} for rejected bearer tokens and {@code AUTHENTICATION_REQUIRED}
 * when no bearer token was supplied. Verification details are logged at debug level only and are not returned.
 * Tokens are never logged.
 */
@Component
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(JsonAuthenticationEntryPoint.class);

    private final ApiErrorResponseWriter writer;

    public JsonAuthenticationEntryPoint(ApiErrorResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        if (authException instanceof OAuth2AuthenticationException) {
            log.debug("Rejected bearer token for {}: {}", request.getRequestURI(), authException.getMessage());
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
            writer.write(request, response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN",
                    "The access token is invalid, expired or not accepted by this API");
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        writer.write(request, response, HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED",
                "A valid Supabase access token is required (Authorization: Bearer <token>)");
    }
}
