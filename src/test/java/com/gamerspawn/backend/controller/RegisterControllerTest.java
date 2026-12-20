package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.controller.RegisterController.RegisterRequest;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.UserRepository;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class RegisterControllerTest {

    private static final String ENCODED_PASSWORD = "$2a$10$encodedPasswordHash";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private RegisterController registerController;

    @Test
    @DisplayName("Should save new user with encoded password and user role")
    void shouldSaveNewUserWithEncodedPasswordAndUserRole() {
        when(userRepository.existsByUsername("new_player")).thenReturn(false);
        when(userRepository.existsByEmail("player@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn(ENCODED_PASSWORD);

        registerController.register(new RegisterRequest("  new_player ", "Player@Mail.com", "Secret123!"));

        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUser.capture());
        assertThat(savedUser.getValue().getUsername()).isEqualTo("new_player");
        assertThat(savedUser.getValue().getEmail()).isEqualTo("player@mail.com");
        assertThat(savedUser.getValue().getPassword()).isEqualTo(ENCODED_PASSWORD);
        assertThat(savedUser.getValue().getRole()).isEqualTo("ROLE_USER");
    }

    @Test
    @DisplayName("Should not register user when username is already taken")
    void shouldNotRegisterUserWhenUsernameIsAlreadyTaken() {
        when(userRepository.existsByUsername("admin")).thenReturn(true);

        assertThatThrownBy(() -> registerController.register(
                new RegisterRequest("admin", "other@mail.com", "Secret123!")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should return conflict when database rejects a duplicated user")
    void shouldReturnConflictWhenDatabaseRejectsADuplicatedUser() {
        when(userRepository.existsByUsername("new_player")).thenReturn(false);
        when(userRepository.existsByEmail("player@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn(ENCODED_PASSWORD);
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> registerController.register(
                new RegisterRequest("new_player", "player@mail.com", "Secret123!")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Should reject password shorter than 8 characters without querying the database")
    void shouldRejectPasswordShorterThan8CharactersWithoutQueryingTheDatabase() {
        assertThatThrownBy(() -> registerController.register(
                new RegisterRequest("new_player", "player@mail.com", "short")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Should accept valid email formats")
    void shouldAcceptValidEmailFormats() {
        for (String email : new String[] {"user@mail.com", "a@b.cl", "first.last@duocuc.cl", "x_y@sub.domain.org"}) {
            assertThat(RegisterController.EMAIL.matcher(email).matches()).as(email).isTrue();
        }
    }

    @Test
    @DisplayName("Should reject invalid email formats")
    void shouldRejectInvalidEmailFormats() {
        for (String email : new String[] {"user", "user@", "user@mail", "@mail.com", "user@.com", "user@mail..com", "a b@mail.com", "a@b@c.com"}) {
            assertThat(RegisterController.EMAIL.matcher(email).matches()).as(email).isFalse();
        }
    }

    @Test
    @DisplayName("Should reject long malformed email quickly to prevent ReDoS")
    void shouldRejectLongMalformedEmailQuicklyToPreventReDoS() {
        String malicious = "a@" + "b".repeat(50_000) + "!";
        long start = System.nanoTime();
        boolean matches = RegisterController.EMAIL.matcher(malicious).matches();
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(matches).isFalse();
        assertThat(elapsed).isLessThan(Duration.ofMillis(200));
    }

    static Stream<Arguments> invalidRegistrations() {
        return Stream.of(
                Arguments.of("missing username", new RegisterRequest(null, "player@mail.com", "Secret123!")),
                Arguments.of("username too short", new RegisterRequest("ab", "player@mail.com", "Secret123!")),
                Arguments.of("username with spaces", new RegisterRequest("new player", "player@mail.com", "Secret123!")),
                Arguments.of("username too long", new RegisterRequest("a".repeat(31), "player@mail.com", "Secret123!")),
                Arguments.of("missing email", new RegisterRequest("new_player", null, "Secret123!")),
                Arguments.of("malformed email", new RegisterRequest("new_player", "player@mail", "Secret123!")),
                Arguments.of("email over 254 characters",
                        new RegisterRequest("new_player", "a".repeat(245) + "@mail.com.cl", "Secret123!")),
                Arguments.of("missing password", new RegisterRequest("new_player", "player@mail.com", null)),
                Arguments.of("password over 72 bytes",
                        new RegisterRequest("new_player", "player@mail.com", "ñ".repeat(37))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRegistrations")
    @DisplayName("Should reject invalid registration data with bad request without touching the database")
    void shouldRejectInvalidRegistrationDataWithBadRequestWithoutTouchingTheDatabase(
            String scenario, RegisterRequest request) {
        assertThatThrownBy(() -> registerController.register(request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Should reject a missing request body with bad request")
    void shouldRejectAMissingRequestBodyWithBadRequest() {
        assertThatThrownBy(() -> registerController.register(null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Should accept a password of exactly 8 characters and 72 bytes")
    void shouldAcceptAPasswordOfExactly8CharactersAnd72Bytes() {
        when(passwordEncoder.encode(any())).thenReturn(ENCODED_PASSWORD);

        registerController.register(new RegisterRequest("new_player", "player@mail.com", "Secret1!"));
        registerController.register(new RegisterRequest("other_player", "other@mail.com", "ñ".repeat(36)));

        verify(userRepository, times(2)).save(any(User.class));
    }

    @Test
    @DisplayName("Should not register user when email is already taken")
    void shouldNotRegisterUserWhenEmailIsAlreadyTaken() {
        when(userRepository.existsByUsername("new_player")).thenReturn(false);
        when(userRepository.existsByEmail("admin@gamerspawn.com")).thenReturn(true);

        assertThatThrownBy(() -> registerController.register(
                new RegisterRequest("new_player", "Admin@GamerSpawn.com", "Secret123!")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }
}
