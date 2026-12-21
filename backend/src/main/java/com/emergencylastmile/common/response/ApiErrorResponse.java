package com.emergencylastmile.common.response;

import java.time.Instant;
import org.springframework.http.HttpStatus;

/**
 * Uniform JSON error body for all API errors (including 401/403 from Spring Security).
 *
 * @param code stable machine-readable error code (e.g. {@code INVALID_TOKEN}, {@code PROFILE_NOT_PROVISIONED})
 */
public record ApiErrorResponse(Instant timestamp, int status, String error, String code, String message, String path) {

    public static ApiErrorResponse of(HttpStatus status, String code, String message, String path) {
        return new ApiErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), code, message, path);
    }
}
