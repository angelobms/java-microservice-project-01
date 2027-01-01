package com.bmsti.payment.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret";

    private final JwtTokenProvider provider = new JwtTokenProvider();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(provider, "secretKey", SECRET);
        provider.init();
    }

    @Test
    void acceptsTokenSignedWithSharedSecret() {
        assertThat(provider.validateToken(token(SECRET, 60_000))).isTrue();
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        assertThat(provider.validateToken(token("another-secret", 60_000))).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        assertThat(provider.validateToken(token(SECRET, -60_000))).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "not-a-jwt", "a.b.c"})
    void rejectsMalformedToken(String token) {
        assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void readsUserNameFromToken() {
        assertThat(provider.getUserName(token(SECRET, 60_000))).isEqualTo("user");
    }

    @Test
    void doesNotReadUserNameFromExpiredToken() {
        String expired = token(SECRET, -60_000);

        assertThatThrownBy(() -> provider.getUserName(expired)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void createsAuthenticatedAuthentication() {
        Authentication authentication = provider.getAuthentication(token(SECRET, 60_000));

        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    void resolvesBearerToken() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc");

        assertThat(provider.resolveToken(request)).isEqualTo("abc");
    }

    @Test
    void ignoresMissingOrNonBearerAuthorization() {
        MockHttpServletRequest basic = new MockHttpServletRequest();
        basic.addHeader("Authorization", "Basic abc");

        assertThat(provider.resolveToken(new MockHttpServletRequest())).isNull();
        assertThat(provider.resolveToken(basic)).isNull();
    }

    private static String token(String secret, long expiresInMillis) {
        return Jwts.builder()
                .setSubject("user")
                .setExpiration(new Date(System.currentTimeMillis() + expiresInMillis))
                .signWith(SignatureAlgorithm.HS256, secret.getBytes())
                .compact();
    }

}
