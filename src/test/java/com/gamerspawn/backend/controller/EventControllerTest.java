package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.controller.EventController.EventRequest;
import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    private static final LocalDate NEXT_WEEK = LocalDate.now().plusDays(7);
    private static final LocalDate YESTERDAY = LocalDate.now().minusDays(1);
    private static final String HTTPS_LINK = "https://tickets.example.com/event";

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventController eventController;

    private final Authentication user1 = new UsernamePasswordAuthenticationToken("user1", null);

    @Test
    @DisplayName("Should create event owned by the authenticated user")
    void shouldCreateEventOwnedByTheAuthenticatedUser() {
        User author = userNamed("user1");
        when(userRepository.findByUsername("user1")).thenReturn(author);
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Event event = eventController.createEvent(requestWith(NEXT_WEEK, HTTPS_LINK), user1);

        assertThat(event.getCreatedBy()).isSameAs(author);
        assertThat(event.getOrganizer()).isEqualTo("user1");
        assertThat(event.getModality()).isEqualTo("ONLINE");
        assertThat(event.getAccessLink()).isEqualTo(HTTPS_LINK);
    }

    @Test
    @DisplayName("Should not create event with a past date")
    void shouldNotCreateEventWithAPastDate() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(requestWith(YESTERDAY, HTTPS_LINK), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event with an access link that is not https")
    void shouldNotCreateEventWithAnAccessLinkThatIsNotHttps() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(
                requestWith(NEXT_WEEK, "javascript:alert(1)"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event when authenticated user no longer exists")
    void shouldNotCreateEventWhenAuthenticatedUserNoLongerExists() {
        when(userRepository.findByUsername("user1")).thenReturn(null);

        assertThatThrownBy(() -> eventController.createEvent(requestWith(NEXT_WEEK, HTTPS_LINK), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(eventRepository, never()).save(any());
    }

    private EventRequest requestWith(LocalDate eventDate, String accessLink) {
        return new EventRequest(
                "Online Tournament",
                eventDate,
                LocalTime.of(18, 0),
                "Discord",
                accessLink,
                "Torneo eSports",
                "Valorant",
                "Torneo",
                "Chile",
                "Santiago",
                "online",
                "Five versus five tournament.",
                null,
                null,
                null,
                null);
    }

    private User userNamed(String username) {
        User user = new User();
        user.setUsername(username);
        return user;
    }
}
