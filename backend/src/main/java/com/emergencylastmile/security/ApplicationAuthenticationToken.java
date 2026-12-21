package com.emergencylastmile.security;

import java.util.Collection;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.Transient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

/**
 * Authentication for a verified Supabase access token. The principal is the {@link AuthenticatedUser}
 * (inject with {@code @AuthenticationPrincipal AuthenticatedUser}); the verified {@link Jwt} is the token.
 * Transient: never stored in an HTTP session.
 */
@Transient
public class ApplicationAuthenticationToken extends AbstractOAuth2TokenAuthenticationToken<Jwt> {

    private static final long serialVersionUID = 1L;

    private final AuthenticatedUser authenticatedUser;

    public ApplicationAuthenticationToken(Jwt jwt, AuthenticatedUser authenticatedUser,
            Collection<? extends GrantedAuthority> authorities) {
        super(jwt, authenticatedUser, jwt, authorities);
        this.authenticatedUser = authenticatedUser;
        setAuthenticated(true);
    }

    public AuthenticatedUser getAuthenticatedUser() {
        return authenticatedUser;
    }

    @Override
    public Map<String, Object> getTokenAttributes() {
        return getToken().getClaims();
    }

    @Override
    public String getName() {
        return authenticatedUser.userId().toString();
    }
}
