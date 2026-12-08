package com.gamerspawn.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.security.WeakKeyException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConstantsTest {

    @Test
    @DisplayName("Should create HMAC SHA-256 key from a secret of at least 32 bytes")
    void shouldCreateHmacSha256KeyFromASecretOfAtLeast32Bytes() {
        String secret = "test-secret-key-with-at-least-32-bytes";

        Key key = Constants.getSigningKey(secret);

        assertThat(key.getAlgorithm()).isEqualTo("HmacSHA256");
        assertThat(key.getEncoded()).isEqualTo(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Should reject secret shorter than 32 bytes")
    void shouldRejectSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> Constants.getSigningKey("short-secret"))
                .isInstanceOf(WeakKeyException.class);
    }
}
