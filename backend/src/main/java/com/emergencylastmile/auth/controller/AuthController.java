package com.emergencylastmile.auth.controller;

import com.emergencylastmile.auth.dto.ProvisionProfileRequest;
import com.emergencylastmile.auth.dto.UserProfileResponse;
import com.emergencylastmile.auth.service.ProvisioningResult;
import com.emergencylastmile.auth.service.UserProvisioningService;
import com.emergencylastmile.common.exception.ApiException;
import com.emergencylastmile.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Application onboarding for Supabase Auth users. Both endpoints require a valid Supabase access token but no
 * application role, so a newly registered user can complete provisioning.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserProvisioningService provisioningService;

    public AuthController(UserProvisioningService provisioningService) {
        this.provisioningService = provisioningService;
    }

    /**
     * Creates the caller's {@code COMMUNITY_MEMBER} profile if absent (201), or returns the existing profile
     * unchanged (200). Identity is taken only from the verified token. Role and identity fields are rejected.
     */
    @PostMapping("/provision")
    public ResponseEntity<UserProfileResponse> provision(
            @AuthenticationPrincipal(errorOnInvalidType = true) AuthenticatedUser caller,
            @Valid @RequestBody(required = false) ProvisionProfileRequest request) {
        if (request != null && !request.getUnsupportedFields().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_FIELDS",
                    "Unsupported field(s): " + String.join(", ", request.getUnsupportedFields())
                            + ". Identity and role are never accepted from the request.");
        }
        ProvisioningResult result = provisioningService.provision(caller.userId(), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(UserProfileResponse.from(result.profile()));
    }

    /** Returns the caller's profile, or 404 {@code PROFILE_NOT_PROVISIONED} if provisioning has not been done. */
    @GetMapping("/me")
    public UserProfileResponse currentUser(
            @AuthenticationPrincipal(errorOnInvalidType = true) AuthenticatedUser caller) {
        return provisioningService.findProfile(caller.userId())
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROFILE_NOT_PROVISIONED",
                        "No application profile exists yet. Call POST /api/v1/auth/provision"));
    }
}
