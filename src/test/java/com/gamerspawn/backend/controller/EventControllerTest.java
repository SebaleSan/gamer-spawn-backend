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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    @Test
    @DisplayName("Should list public and private events ordered by date")
    void shouldListPublicAndPrivateEventsOrderedByDate() {
        List<Event> events = List.of(new Event(), new Event());
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(events);

        assertThat(eventController.getEvents()).isSameAs(events);
        assertThat(eventController.getPrivateEvents()).isSameAs(events);
    }

    @Test
    @DisplayName("Should search only upcoming events when no date is given")
    void shouldSearchOnlyUpcomingEventsWhenNoDateIsGiven() {
        List<Event> events = List.of(new Event());
        when(eventRepository.findByTitleContainingIgnoreCaseAndVideoGameContainingIgnoreCaseAndEventTypeContainingIgnoreCaseAndCategoryContainingIgnoreCaseAndCountryContainingIgnoreCaseAndCityContainingIgnoreCaseAndModalityContainingIgnoreCaseAndEventDateGreaterThanEqualOrderByEventDateAsc(
                "jam", "", "", "", "", "", "", LocalDate.now())).thenReturn(events);

        assertThat(eventController.searchEvents("jam", "", "", "", "", "", "", null)).isSameAs(events);
    }

    @Test
    @DisplayName("Should search events from the date given by the user")
    void shouldSearchEventsFromTheDateGivenByTheUser() {
        when(eventRepository.findByTitleContainingIgnoreCaseAndVideoGameContainingIgnoreCaseAndEventTypeContainingIgnoreCaseAndCategoryContainingIgnoreCaseAndCountryContainingIgnoreCaseAndCityContainingIgnoreCaseAndModalityContainingIgnoreCaseAndEventDateGreaterThanEqualOrderByEventDateAsc(
                "", "", "", "", "", "Santiago", "", NEXT_WEEK)).thenReturn(List.of());

        assertThat(eventController.searchEvents("", "", "", "", "", "Santiago", "", NEXT_WEEK)).isEmpty();
    }

    @Test
    @DisplayName("Should list only the events created by the authenticated user")
    void shouldListOnlyTheEventsCreatedByTheAuthenticatedUser() {
        List<Event> myEvents = List.of(new Event());
        when(eventRepository.findByCreatedByUsernameOrderByEventDateAsc("user1")).thenReturn(myEvents);

        assertThat(eventController.getMyEvents(user1)).isSameAs(myEvents);
    }

    @Test
    @DisplayName("Should return the event requested by id or not found")
    void shouldReturnTheEventRequestedByIdOrNotFound() {
        Event event = new Event();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseEntity<Event> found = eventController.getEventById(1L);
        ResponseEntity<Event> missing = eventController.getEventById(99L);

        assertThat(found.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(found.getBody()).isSameAs(event);
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Should keep the organizer and a css safe image given by the user")
    void shouldKeepTheOrganizerAndACssSafeImageGivenByTheUser() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Event event = eventController.createEvent(
                requestWith("  Retro Night  ", "presencial", " Retro Club ", "https://i.imgur.com/poster.jpg"), user1);

        assertThat(event.getTitle()).isEqualTo("Retro Night");
        assertThat(event.getModality()).isEqualTo("PRESENCIAL");
        assertThat(event.getOrganizer()).isEqualTo("Retro Club");
        assertThat(event.getImageUrl()).isEqualTo("https://i.imgur.com/poster.jpg");
        assertThat(event.getAccessLink()).isNull();
    }

    @Test
    @DisplayName("Should not create event without data or without a date")
    void shouldNotCreateEventWithoutDataOrWithoutADate() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(null, user1))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> eventController.createEvent(requestWith(null, HTTPS_LINK), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event with a modality other than presencial or online")
    void shouldNotCreateEventWithAModalityOtherThanPresencialOrOnline() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(requestWith("Jam", "hybrid", null, null), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event with a blank required field or a field longer than 255 characters")
    void shouldNotCreateEventWithABlankRequiredFieldOrAFieldLongerThan255Characters() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(requestWith("   ", "online", null, null), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> eventController.createEvent(requestWith("a".repeat(256), "online", null, null), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event with an image url that could break out of the css")
    void shouldNotCreateEventWithAnImageUrlThatCouldBreakOutOfTheCss() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(
                requestWith("Jam", "online", null, "https://i.imgur.com/a.jpg');background:url('x"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create event with an image hosted outside the allowed image hosts")
    void shouldNotCreateEventWithAnImageHostedOutsideTheAllowedImageHosts() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));

        assertThatThrownBy(() -> eventController.createEvent(
                requestWith("Jam", "online", null, "https://example.com/poster.jpg"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(eventRepository, never()).save(any());
    }

    private EventRequest requestWith(String title, String modality, String organizer, String imageUrl) {
        return new EventRequest(
                title,
                NEXT_WEEK,
                LocalTime.of(20, 0),
                "La Serena",
                null,
                "Noche temática",
                "Street Fighter II",
                "Retro",
                "Chile",
                "La Serena",
                modality,
                "Classic arcade night.",
                organizer,
                null,
                null,
                imageUrl);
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

    @Test
    @DisplayName("Should store blank optional links as empty instead of validating them")
    void shouldStoreBlankOptionalLinksAsEmptyInsteadOfValidatingThem() {
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));
        when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Event event = eventController.createEvent(requestWith("Retro Night", "online", null, "   "), user1);

        assertThat(event.getImageUrl()).isNull();
        assertThat(event.getAccessLink()).isNull();
    }
}
