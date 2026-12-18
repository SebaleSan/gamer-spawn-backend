package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.controller.EventRatingController.RatingRequest;
import com.gamerspawn.backend.controller.EventRatingController.RatingResponse;
import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.EventRating;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventRatingRepository;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class EventRatingControllerTest {

    private static final Long EVENT_ID = 1L;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventRatingRepository ratingRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EventRatingController eventRatingController;

    private final Authentication user1 = new UsernamePasswordAuthenticationToken("user1", null);

    @Test
    @DisplayName("Should create new rating and return the updated average")
    void shouldCreateNewRatingAndReturnTheUpdatedAverage() {
        Event event = eventWithId(EVENT_ID);
        User author = userNamed("user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("user1")).thenReturn(author);
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.empty());
        when(ratingRepository.findAverageScoreByEventId(EVENT_ID)).thenReturn(4.5);
        when(ratingRepository.countByEventId(EVENT_ID)).thenReturn(2L);

        RatingResponse response = eventRatingController.saveRating(EVENT_ID, new RatingRequest(4), user1);

        ArgumentCaptor<EventRating> savedRating = ArgumentCaptor.forClass(EventRating.class);
        verify(ratingRepository).save(savedRating.capture());
        assertThat(savedRating.getValue().getEvent()).isSameAs(event);
        assertThat(savedRating.getValue().getUser()).isSameAs(author);
        assertThat(savedRating.getValue().getScore()).isEqualTo(4);
        assertThat(response).isEqualTo(new RatingResponse(4.5, 2L, 4));
    }

    @Test
    @DisplayName("Should update existing rating instead of creating a duplicate")
    void shouldUpdateExistingRatingInsteadOfCreatingADuplicate() {
        LocalDateTime originalCreation = LocalDateTime.of(2026, 1, 10, 12, 0);
        EventRating existingRating = new EventRating();
        existingRating.setId(5L);
        existingRating.setScore(2);
        existingRating.setCreatedAt(originalCreation);
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(userRepository.findByUsername("user1")).thenReturn(userNamed("user1"));
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.of(existingRating));

        eventRatingController.saveRating(EVENT_ID, new RatingRequest(5), user1);

        verify(ratingRepository).save(existingRating);
        assertThat(existingRating.getScore()).isEqualTo(5);
        assertThat(existingRating.getCreatedAt()).isEqualTo(originalCreation);
        assertThat(existingRating.getUpdatedAt()).isAfter(originalCreation);
    }

    @ParameterizedTest(name = "score = {0}")
    @NullSource
    @ValueSource(ints = {0, 6, -1})
    @DisplayName("Should reject score outside the range from 1 to 5")
    void shouldRejectScoreOutsideTheRangeFrom1To5(Integer score) {
        assertThatThrownBy(() -> eventRatingController.saveRating(EVENT_ID, new RatingRequest(score), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(eventRepository, ratingRepository, userRepository);
    }

    @Test
    @DisplayName("Should not rate an event that does not exist")
    void shouldNotRateAnEventThatDoesNotExist() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventRatingController.saveRating(EVENT_ID, new RatingRequest(3), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(ratingRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should return the average, the total and the score of the authenticated user")
    void shouldReturnTheAverageTheTotalAndTheScoreOfTheAuthenticatedUser() {
        EventRating ownRating = new EventRating();
        ownRating.setScore(5);
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.of(ownRating));
        when(ratingRepository.findAverageScoreByEventId(EVENT_ID)).thenReturn(4.0);
        when(ratingRepository.countByEventId(EVENT_ID)).thenReturn(3L);

        assertThat(eventRatingController.getRating(EVENT_ID, user1)).isEqualTo(new RatingResponse(4.0, 3L, 5));
    }

    @Test
    @DisplayName("Should return no personal score when the user has not rated the event")
    void shouldReturnNoPersonalScoreWhenTheUserHasNotRatedTheEvent() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.empty());
        when(ratingRepository.findAverageScoreByEventId(EVENT_ID)).thenReturn(null);
        when(ratingRepository.countByEventId(EVENT_ID)).thenReturn(0L);

        assertThat(eventRatingController.getRating(EVENT_ID, user1)).isEqualTo(new RatingResponse(null, 0L, null));
    }

    @Test
    @DisplayName("Should not return the rating of an event that does not exist")
    void shouldNotReturnTheRatingOfAnEventThatDoesNotExist() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventRatingController.getRating(EVENT_ID, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(ratingRepository);
    }

    @Test
    @DisplayName("Should delete the user's own rating and return the recalculated average")
    void shouldDeleteTheUsersOwnRatingAndReturnTheRecalculatedAverage() {
        EventRating ownRating = new EventRating();
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.of(ownRating));
        when(ratingRepository.findAverageScoreByEventId(EVENT_ID)).thenReturn(3.0);
        when(ratingRepository.countByEventId(EVENT_ID)).thenReturn(1L);

        RatingResponse response = eventRatingController.deleteRating(EVENT_ID, user1);

        verify(ratingRepository).delete(ownRating);
        assertThat(response).isEqualTo(new RatingResponse(3.0, 1L, null));
    }

    @Test
    @DisplayName("Should not delete a rating the user never made")
    void shouldNotDeleteARatingTheUserNeverMade() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(ratingRepository.findByEventIdAndUserUsername(EVENT_ID, "user1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventRatingController.deleteRating(EVENT_ID, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(ratingRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should not rate when the authenticated user no longer exists")
    void shouldNotRateWhenTheAuthenticatedUserNoLongerExists() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(userRepository.findByUsername("user1")).thenReturn(null);

        assertThatThrownBy(() -> eventRatingController.saveRating(EVENT_ID, new RatingRequest(4), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(ratingRepository, never()).save(any());
    }

    private Event eventWithId(Long id) {
        Event event = new Event();
        event.setId(id);
        return event;
    }

    private User userNamed(String username) {
        User user = new User();
        user.setUsername(username);
        return user;
    }

    @Test
    @DisplayName("Should reject a rating request without body")
    void shouldRejectARatingRequestWithoutBody() {
        assertThatThrownBy(() -> eventRatingController.saveRating(EVENT_ID, null, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(eventRepository, ratingRepository, userRepository);
    }
}
