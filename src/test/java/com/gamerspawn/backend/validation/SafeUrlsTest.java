package com.gamerspawn.backend.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SafeUrlsTest {

    @Test
    void acceptsPlainHttpsImageUrl() {
        assertThat(SafeUrls.requireCssSafeHttps("https://example.com/banner.jpg", 255))
                .isEqualTo("https://example.com/banner.jpg");
    }

    @Test
    void rejectsUrlsThatCouldBreakOutOfCssUrl() {
        String[] invalid = {
                "https://example.com/a.jpg);background:red",
                "https://example.com/a.jpg'",
                "https://example.com/a(1).jpg",
                "https://example.com/a.jpg;color:red",
        };

        for (String url : invalid) {
            assertThatThrownBy(() -> SafeUrls.requireCssSafeHttps(url, 255))
                    .as(url)
                    .isInstanceOf(ResponseStatusException.class);
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "https://exa mple.com/a.jpg",
            "https:///missing-host.jpg",
            "http://example.com/a.jpg",
            "javascript:alert(1)",
            "https://user:pass@example.com/a.jpg"
    })
    void rejectsMissingMalformedOrNonHttpsUrlsWithBadRequest(String url) {
        assertThatThrownBy(() -> SafeUrls.requireHttps(url, 255))
                .as(String.valueOf(url))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void trimsAndAcceptsHttpsUrlWithUppercaseScheme() {
        assertThat(SafeUrls.requireHttps("  HTTPS://example.com/a.jpg ", 255).toString())
                .isEqualTo("HTTPS://example.com/a.jpg");
    }
}
