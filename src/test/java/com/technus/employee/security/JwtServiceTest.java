package com.technus.employee.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.ExpiredJwtException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "Y2hhdmUtc2VjcmV0YS1sb2NhbC1wYXJhLWRldi1jb20tMjU2LWJpdHMtZGUtdGFtYW5obw==";

    private final JwtService jwtService = new JwtService(TEST_SECRET, 60_000L);

    @Test
    void shouldGenerateAndValidateTokenForMatchingUser() {
        UserDetails user = new User("admin", "encoded", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("admin");
        assertThat(jwtService.isValid(token, user)).isTrue();
    }

    @Test
    void shouldReturnFalseWhenTokenBelongsToDifferentUser() {
        UserDetails admin = new User("admin", "encoded", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        UserDetails other = new User("viewer", "encoded", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        String token = jwtService.generateToken(admin);

        assertThat(jwtService.isValid(token, other)).isFalse();
    }

    @Test
    void shouldThrowExpiredJwtExceptionForExpiredToken() {
        JwtService expiredJwtService = new JwtService(TEST_SECRET, -1_000L);
        UserDetails user = new User("admin", "encoded", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        String token = expiredJwtService.generateToken(user);

        assertThatThrownBy(() -> expiredJwtService.extractUsername(token))
                .isInstanceOf(ExpiredJwtException.class);
    }
}
