package com.emergencylastmile.security;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * The authenticated caller: the verified Supabase identity ({@code sub} = {@code auth.users.id} =
 * {@code app_users.user_id}) plus the trusted application role loaded from {@code app_users}.
 *
 * @param userId verified JWT subject
 * @param role   application role from {@code app_users}, or {@code null} if the user has not been provisioned
 * @param active {@code app_users.is_active}; always {@code false} when unprovisioned
 */
public record AuthenticatedUser(UUID userId, UserRole role, boolean active) implements Serializable {

    public AuthenticatedUser {
        Objects.requireNonNull(userId, "userId");
        if (role == null && active) {
            throw new IllegalArgumentException("An unprovisioned user cannot be active");
        }
    }

    public static AuthenticatedUser unprovisioned(UUID userId) {
        return new AuthenticatedUser(userId, null, false);
    }

    public static AuthenticatedUser fromProfile(AppUser profile) {
        return new AuthenticatedUser(profile.getUserId(), profile.getRole(), Boolean.TRUE.equals(profile.getActive()));
    }

    public boolean provisioned() {
        return role != null;
    }

    public boolean hasActiveProfile() {
        return provisioned() && active;
    }

    public boolean hasRole(UserRole expected) {
        return hasActiveProfile() && role == expected;
    }

    public boolean hasPermission(Permission permission) {
        return hasActiveProfile() && ApplicationAuthorities.permissionsFor(role).contains(permission);
    }
}
