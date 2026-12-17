package com.medikart.security;

import com.medikart.user.User;
import com.medikart.user.UserRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.core.convert.converter.Converter;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Turns a verified Firebase token into the authentication of the request, with the roles of the
 * account (plan 5.5, report §4 "the role is always assigned by the backend, never by the client").
 *
 * <p>The only source of a role is {@code users.role} in MongoDB, found through the Firebase uid
 * ({@code sub}). No claim of the token is ever read as a role or an authority, whatever its name.
 * The authentication gets exactly one authority, {@code ROLE_PATIENT}, {@code ROLE_DOCTOR} or
 * {@code ROLE_ADMIN}, and none when:
 *
 * <ul>
 *   <li>there is no {@code users} document yet (the first login before {@code POST /users/me});
 *   <li>the account is deleted ({@code deletedAt} set): it keeps no access.
 * </ul>
 *
 * The two cases are told apart only by {@link AccountAuthentication#accountDeleted()}, which the
 * 403 answer uses ({@code ACCOUNT_DELETED} or {@code FORBIDDEN}, plan 5.14).
 *
 * Such a request is still authenticated (the token is valid), so it reaches the routes that only
 * need a valid token; every other route answers 403 (see {@link SecurityConfig}).
 */
@Component
class AccountAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository users;

    AccountAuthenticationConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        try {
            Optional<User> account = users.findByFirebaseUid(jwt.getSubject());
            boolean deleted = account.map(user -> user.deletedAt() != null).orElse(false);
            List<GrantedAuthority> authorities = account.filter(user -> user.deletedAt() == null)
                    .map(AccountAuthenticationConverter::authorityOf)
                    .orElse(List.of());
            return new AccountAuthentication(jwt, authorities, deleted);
        } catch (DataAccessException e) {
            // The database is down: not the token's fault, so not a 401 (see ApiAuthenticationEntryPoint)
            throw new InternalAuthenticationServiceException("The account could not be read", e);
        }
    }

    private static List<GrantedAuthority> authorityOf(User user) {
        return user.role() == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + user.role()));
    }
}
