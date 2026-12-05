package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.config.JWTAuthenticationConfig;
import com.gamerspawn.backend.service.MyUserDetailsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class LoginControllerTest {

    private static final String STORED_PASSWORD_HASH = "$2a$10$storedPasswordHash";

    @Mock
    private JWTAuthenticationConfig jwtAuthenticationConfig;

    @Mock
    private MyUserDetailsService userDetailsService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private LoginController loginController;

    private final UserDetails admin = User.withUsername("admin")
            .password(STORED_PASSWORD_HASH)
            .roles("ADMIN")
            .build();

    @Test
    @DisplayName("Should return token when credentials are valid")
    void shouldReturnTokenWhenCredentialsAreValid() {
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(admin);
        when(passwordEncoder.matches("admin", STORED_PASSWORD_HASH)).thenReturn(true);
        when(jwtAuthenticationConfig.getJWTToken(admin)).thenReturn("Bearer valid-token");

        ResponseEntity<String> response = loginController.login("admin", "admin");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("Bearer valid-token");
    }

    @Test
    @DisplayName("Should not return token when password is wrong")
    void shouldNotReturnTokenWhenPasswordIsWrong() {
        when(userDetailsService.loadUserByUsername("admin")).thenReturn(admin);
        when(passwordEncoder.matches("wrong-password", STORED_PASSWORD_HASH)).thenReturn(false);

        ResponseEntity<String> response = loginController.login("admin", "wrong-password");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(jwtAuthenticationConfig, never()).getJWTToken(any());
    }

    @Test
    @DisplayName("Should not return token when user does not exist")
    void shouldNotReturnTokenWhenUserDoesNotExist() {
        when(userDetailsService.loadUserByUsername("ghost"))
                .thenThrow(new UsernameNotFoundException("ghost"));

        ResponseEntity<String> response = loginController.login("ghost", "any-password");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(jwtAuthenticationConfig, never()).getJWTToken(any());
    }

    @Test
    @DisplayName("Should reject password longer than 72 bytes without querying the user")
    void shouldRejectPasswordLongerThan72BytesWithoutQueryingTheUser() {
        ResponseEntity<String> response = loginController.login("admin", "a".repeat(73));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(userDetailsService, passwordEncoder, jwtAuthenticationConfig);
    }
}
