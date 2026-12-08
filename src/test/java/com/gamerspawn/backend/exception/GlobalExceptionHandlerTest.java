package com.gamerspawn.backend.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("Should return bad request naming the invalid parameter")
    void shouldReturnBadRequestNamingTheInvalidParameter() {
        ResponseEntity<Map<String, String>> response = handler.handleInvalidParameter(mismatch("id", "abc"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .containsEntry("error", "Bad Request")
                .containsEntry("message", "El parámetro 'id' tiene un formato inválido.");
    }

    @Test
    @DisplayName("Should not reflect the rejected value in the response")
    void shouldNotReflectTheRejectedValueInTheResponse() {
        String maliciousValue = "<script>alert(1)</script>";

        ResponseEntity<Map<String, String>> response = handler.handleInvalidParameter(mismatch("id", maliciousValue));

        assertThat(response.getBody().values()).noneMatch(value -> value.contains(maliciousValue));
    }

    private MethodArgumentTypeMismatchException mismatch(String parameterName, String rejectedValue) {
        return new MethodArgumentTypeMismatchException(
                rejectedValue,
                Long.class,
                parameterName,
                null,
                new NumberFormatException(rejectedValue));
    }
}
