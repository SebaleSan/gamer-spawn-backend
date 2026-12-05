package com.gamerspawn.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.time.Duration;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

class JWTAuthenticationConfigTest {

    private static final String SECRET = "test-secret-key-with-at-least-32-bytes";
    private static final String OTHER_SECRET = "another-secret-key-with-at-least-32-bytes";

    private final JWTAuthenticationConfig jwtAuthenticationConfig = new JWTAuthenticationConfig(SECRET);

    private final UserDetails admin = User.withUsername("admin")
            .password("unused")
            .authorities("ROLE_ADMIN")
            .build();

    @Test
    @DisplayName("Should generate token with username, roles and issuer")
    void shouldGenerateTokenWithUsernameRolesAndIssuer() {
        Claims claims = parse(jwtAuthenticationConfig.getJWTToken(admin), SECRET);

        assertThat(claims.getSubject()).isEqualTo("admin");
        assertThat(claims.getIssuer()).isEqualTo(Constants.ISSUER_INFO);
        assertThat(claims.get("authorities", List.class)).containsExactly("ROLE_ADMIN");
    }

    @Test
    @DisplayName("Should generate token that expires after 24 hours")
    void shouldGenerateTokenThatExpiresAfter24Hours() {
        Claims claims = parse(jwtAuthenticationConfig.getJWTToken(admin), SECRET);

        Duration validity = Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant());

        assertThat(validity).isBetween(Duration.ofHours(24).minusSeconds(1), Duration.ofHours(24));
    }

    @Test
    @DisplayName("Should generate token that is rejected when verified with another key")
    void shouldGenerateTokenThatIsRejectedWhenVerifiedWithAnotherKey() {
        String token = jwtAuthenticationConfig.getJWTToken(admin);

        assertThatThrownBy(() -> parse(token, OTHER_SECRET)).isInstanceOf(JwtException.class);
    }

    private Claims parse(String token, String secret) {
        SecretKey key = (SecretKey) Constants.getSigningKey(secret);
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}
