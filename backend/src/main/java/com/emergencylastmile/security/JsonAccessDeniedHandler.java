package com.emergencylastmile.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * JSON 403 responses for authenticated callers. Distinguishes an unprovisioned profile
 * ({@code PROFILE_NOT_PROVISIONED}), a deactivated profile ({@code ACCOUNT_INACTIVE}) and an insufficient role or
 * permission ({@code ACCESS_DENIED}).
 */
@Component
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ApiErrorResponseWriter writer;

    public JsonAccessDeniedHandler(ApiErrorResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof ApplicationAuthenticationToken token) {
            AuthenticatedUser user = token.getAuthenticatedUser();
            if (!user.provisioned()) {
                writer.write(request, response, HttpStatus.FORBIDDEN, "PROFILE_NOT_PROVISIONED",
                        "Complete application profile provisioning (POST /api/v1/auth/provision) first");
                return;
            }
            if (!user.active()) {
                writer.write(request, response, HttpStatus.FORBIDDEN, "ACCOUNT_INACTIVE",
                        "This application account is deactivated");
                return;
            }
        }
        writer.write(request, response, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Your application role does not permit this operation");
    }
}
