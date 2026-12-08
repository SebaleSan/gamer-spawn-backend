package com.gamerspawn.backend;

import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class BackendApplicationMainTest {

    @Test
    @DisplayName("Should start Spring application with the given arguments")
    void shouldStartSpringApplicationWithTheGivenArguments() {
        String[] args = {"--server.port=9999"};

        try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
            BackendApplication.main(args);

            springApplication.verify(() -> SpringApplication.run(BackendApplication.class, args));
        }
    }
}
