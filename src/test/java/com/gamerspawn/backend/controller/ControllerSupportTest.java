package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ControllerSupportTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Test
    @DisplayName("Should return the event or not found")
    void shouldReturnTheEventOrNotFound() {
        Event event = new Event();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.findById(2L)).thenReturn(Optional.empty());

        assertThat(ControllerSupport.requireEvent(eventRepository, 1L)).isSameAs(event);
        assertThatThrownBy(() -> ControllerSupport.requireEvent(eventRepository, 2L))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Should return the authenticated user")
    void shouldReturnTheAuthenticatedUser() {
        User user = new User();
        when(userRepository.findByUsername("user1")).thenReturn(user);

        assertThat(ControllerSupport.requireUser(userRepository, new UsernamePasswordAuthenticationToken("user1", null)))
                .isSameAs(user);
    }

    @Test
    @DisplayName("Should reject a request without authentication before querying users")
    void shouldRejectARequestWithoutAuthenticationBeforeQueryingUsers() {
        assertThatThrownBy(() -> ControllerSupport.requireUser(userRepository, null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should recognize admins only by the admin role")
    void shouldRecognizeAdminsOnlyByTheAdminRole() {
        var admin = UsernamePasswordAuthenticationToken.authenticated(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var userNamedAdmin = UsernamePasswordAuthenticationToken.authenticated(
                "admin-fan", null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        assertThat(ControllerSupport.isAdmin(admin)).isTrue();
        assertThat(ControllerSupport.isAdmin(userNamedAdmin)).isFalse();
    }

    @Test
    @DisplayName("Should reject an authentication without a user name before querying users")
    void shouldRejectAnAuthenticationWithoutAUserNameBeforeQueryingUsers() {
        Authentication anonymous = mock(Authentication.class);

        assertThatThrownBy(() -> ControllerSupport.requireUser(userRepository, anonymous))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(userRepository);
    }
}
