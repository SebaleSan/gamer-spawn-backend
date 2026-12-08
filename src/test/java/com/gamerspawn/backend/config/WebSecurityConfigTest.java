package com.gamerspawn.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class WebSecurityConfigTest {

    private static final String SECRET = "test-secret-key-with-at-least-32-bytes";
    private static final String RAW_PASSWORD = "Sup3rSecret!";

    private final PasswordEncoder passwordEncoder =
            new WebSecurityConfig(new JWTAuthorizationFilter(SECRET)).passwordEncoder();

    @Test
    @DisplayName("Should encode password with BCrypt and match the original password")
    void shouldEncodePasswordWithBCryptAndMatchTheOriginalPassword() {
        String encodedPassword = passwordEncoder.encode(RAW_PASSWORD);

        assertThat(encodedPassword).isNotEqualTo(RAW_PASSWORD).startsWith("$2a$");
        assertThat(passwordEncoder.matches(RAW_PASSWORD, encodedPassword)).isTrue();
    }

    @Test
    @DisplayName("Should not match a wrong password")
    void shouldNotMatchAWrongPassword() {
        String encodedPassword = passwordEncoder.encode(RAW_PASSWORD);

        assertThat(passwordEncoder.matches("WrongPassword1", encodedPassword)).isFalse();
    }

    @Test
    @DisplayName("Should generate a different hash each time for the same password")
    void shouldGenerateADifferentHashEachTimeForTheSamePassword() {
        assertThat(passwordEncoder.encode(RAW_PASSWORD)).isNotEqualTo(passwordEncoder.encode(RAW_PASSWORD));
    }
}
