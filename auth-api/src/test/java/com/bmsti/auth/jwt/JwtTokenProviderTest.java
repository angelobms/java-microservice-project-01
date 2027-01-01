package com.bmsti.auth.jwt;

import com.bmsti.auth.entity.Permission;
import com.bmsti.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtTokenProviderTest {

    private static final String SECRET = "test-secret";
    private static final long EXPIRE_LENGTH = 60_000;

    @Mock
    private UserDetailsService userDetailsService;

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = provider(SECRET, EXPIRE_LENGTH);
    }

    @Test
    void createsTokenWithUserRolesAndExpiration() {
        String token = provider.createToken("user", List.of("Admin", "Manager"));

        Claims claims = Jwts.parser().setSigningKey(SECRET.getBytes()).parseClaimsJws(token).getBody();
        assertThat(claims.getSubject()).isEqualTo("user");
        assertThat(claims.get("roles")).isEqualTo(List.of("Admin", "Manager"));
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(EXPIRE_LENGTH);
    }

    @Test
    void acceptsOwnToken() {
        String token = provider.createToken("user", List.of("Admin"));

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getUserName(token)).isEqualTo("user");
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = provider("another-secret", EXPIRE_LENGTH).createToken("user", List.of("Admin"));

        assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        String token = provider(SECRET, -EXPIRE_LENGTH).createToken("user", List.of("Admin"));

        assertThat(provider.validateToken(token)).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "not-a-jwt", "a.b.c"})
    void rejectsMalformedToken(String token) {
        assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void createsAuthenticationFromTokenUser() {
        Permission admin = new Permission(1L, "Admin");
        User user = new User(1L, "user", "hash", true, true, true, true, List.of(admin));
        when(userDetailsService.loadUserByUsername("user")).thenReturn(user);

        Authentication authentication = provider.getAuthentication(provider.createToken("user", List.of("Admin")));

        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getPrincipal()).isSameAs(user);
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("Admin");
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

    private JwtTokenProvider provider(String secret, long expireLength) {
        JwtTokenProvider jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "secretKey", secret);
        ReflectionTestUtils.setField(jwtTokenProvider, "expireLength", expireLength);
        ReflectionTestUtils.setField(jwtTokenProvider, "userDetailsService", userDetailsService);
        jwtTokenProvider.init();
        return jwtTokenProvider;
    }

}
