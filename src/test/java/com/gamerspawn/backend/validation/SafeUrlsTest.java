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

    @ParameterizedTest
    @ValueSource(strings = {"https://i.imgur.com/banner.jpg", "https://IMAGES.UNSPLASH.COM/photo-1"})
    void acceptsImagesFromAllowedHosts(String url) {
        assertThat(SafeUrls.requireCssSafeImageUrl(url, 255)).isEqualTo(url);
        assertThat(SafeUrls.requireImageUrl(url, 255)).isEqualTo(url);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com/banner.jpg",
            "https://i.imgur.com.evil.com/banner.jpg",
            "https://evil.com/i.imgur.com/banner.jpg",
            "https://i.imgur.com:8443/banner.jpg"
    })
    void rejectsImagesFromOtherHostsOrPorts(String url) {
        assertThatThrownBy(() -> SafeUrls.requireImageUrl(url, 255))
                .as(url)
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.getReason())
                            .isEqualTo("La imagen debe ser un enlace de i.imgur.com o images.unsplash.com.");
                });
    }

    @Test
    void rejectsUrlsThatCouldBreakOutOfCssUrl() {
        String[] invalid = {
                "https://i.imgur.com/a.jpg);background:red",
                "https://i.imgur.com/a.jpg'",
                "https://i.imgur.com/a(1).jpg",
                "https://i.imgur.com/a.jpg;color:red",
        };

        for (String url : invalid) {
            assertThatThrownBy(() -> SafeUrls.requireCssSafeImageUrl(url, 255))
                    .as(url)
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            exception -> assertThat(exception.getReason())
                                    .isEqualTo("La URL contiene caracteres no permitidos."));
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
