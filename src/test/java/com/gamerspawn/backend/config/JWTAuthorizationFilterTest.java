package com.gamerspawn.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

@ExtendWith(MockitoExtension.class)
class JWTAuthorizationFilterTest {

    private static final String SECRET = "test-secret-key-with-at-least-32-bytes";
    private static final String OTHER_SECRET = "another-secret-key-with-at-least-32-bytes";

    @Mock
    private FilterChain filterChain;

    private final JWTAuthorizationFilter filter = new JWTAuthorizationFilter(SECRET);

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    private final MockHttpServletResponse response = new MockHttpServletResponse();

    private final UserDetails admin = User.withUsername("admin")
            .password("unused")
            .authorities("ROLE_ADMIN")
            .build();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should authenticate request with a valid token")
    void shouldAuthenticateRequestWithAValidToken() throws Exception {
        String token = new JWTAuthenticationConfig(SECRET).getJWTToken(admin);
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getName()).isEqualTo("admin");
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should not authenticate request without authorization header")
    void shouldNotAuthenticateRequestWithoutAuthorizationHeader() throws Exception {
        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should reject token signed with another key")
    void shouldRejectTokenSignedWithAnotherKey() throws Exception {
        String forgedToken = new JWTAuthenticationConfig(OTHER_SECRET).getJWTToken(admin);
        request.addHeader("Authorization", "Bearer " + forgedToken);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Should reject expired token")
    void shouldRejectExpiredToken() throws Exception {
        long oneHourAgo = System.currentTimeMillis() - 3_600_000L;
        String expiredToken = Jwts.builder()
                .subject("admin")
                .claim("authorities", List.of("ROLE_ADMIN"))
                .issuedAt(new Date(oneHourAgo - 3_600_000L))
                .expiration(new Date(oneHourAgo))
                .signWith((SecretKey) Constants.getSigningKey(SECRET))
                .compact();
        request.addHeader("Authorization", "Bearer " + expiredToken);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("Should ignore authorization header that does not use the Bearer scheme")
    void shouldIgnoreAuthorizationHeaderThatDoesNotUseTheBearerScheme() throws Exception {
        String token = new JWTAuthenticationConfig(SECRET).getJWTToken(admin);
        request.addHeader("Authorization", "Basic " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should not authenticate a valid token whose authorities claim is not a list")
    void shouldNotAuthenticateAValidTokenWhoseAuthoritiesClaimIsNotAList() throws Exception {
        String token = Jwts.builder()
                .subject("admin")
                .claim("authorities", "ROLE_ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith((SecretKey) Constants.getSigningKey(SECRET))
                .compact();
        request.addHeader("Authorization", "Bearer " + token);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Should reject a malformed token")
    void shouldRejectAMalformedToken() throws Exception {
        request.addHeader("Authorization", "Bearer not-a-jwt");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(any(), any());
    }
}
