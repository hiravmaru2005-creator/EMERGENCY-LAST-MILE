package com.emergencylastmile.security;

import com.emergencylastmile.common.repository.AppUserRepository;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Converts a verified Supabase JWT into an {@link ApplicationAuthenticationToken}.
 *
 * <p>Identity comes only from the verified {@code sub} claim. The application role is loaded from the trusted
 * {@code app_users} table on every request, so role changes and deactivation take effect immediately. JWT claims such
 * as {@code role}, {@code user_metadata} and {@code app_metadata} are never used for authorization.
 *
 * <p>Unprovisioned users are <strong>not</strong> rejected here: they are authenticated with no authorities so that
 * they can reach the provisioning endpoint, and are denied everywhere else by the URL rules.
 */
@Component
public class SupabaseJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AppUserRepository appUserRepository;

    public SupabaseJwtAuthenticationConverter(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        // The decoder has already verified that sub is a canonical UUID.
        UUID userId = UUID.fromString(jwt.getSubject());
        AuthenticatedUser user = appUserRepository.findById(userId)
                .map(AuthenticatedUser::fromProfile)
                .orElseGet(() -> AuthenticatedUser.unprovisioned(userId));
        return new ApplicationAuthenticationToken(jwt, user, ApplicationAuthorities.forUser(user));
    }
}
