package com.emergencylastmile.auth.dto;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import java.time.Instant;
import java.util.UUID;

/** The caller's own application profile. Contains no token, credential or authentication-provider data. */
public record UserProfileResponse(UUID userId, String fullName, String phoneNumber, UserRole role, boolean active,
        Instant createdAt) {

    public static UserProfileResponse from(AppUser profile) {
        return new UserProfileResponse(profile.getUserId(), profile.getFullName(), profile.getPhoneNumber(),
                profile.getRole(), Boolean.TRUE.equals(profile.getActive()), profile.getCreatedAt());
    }
}
