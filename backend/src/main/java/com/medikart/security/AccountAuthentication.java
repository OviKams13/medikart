package com.medikart.security;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * The authentication of a request with a valid Firebase token (plan 5.5), plus one fact that the
 * 403 answer needs (plan 5.14): whether the account exists but was deleted. A deleted account and
 * a missing one both have no authority; only this flag tells them apart, so that the app can show
 * "this account was deleted" instead of opening the profile completion.
 */
final class AccountAuthentication extends JwtAuthenticationToken {

    private final boolean accountDeleted;

    AccountAuthentication(Jwt jwt, Collection<? extends GrantedAuthority> authorities, boolean accountDeleted) {
        super(jwt, authorities, jwt.getSubject());
        this.accountDeleted = accountDeleted;
    }

    boolean accountDeleted() {
        return accountDeleted;
    }
}
