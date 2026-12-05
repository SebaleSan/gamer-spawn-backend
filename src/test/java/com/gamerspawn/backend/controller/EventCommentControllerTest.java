package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.controller.EventCommentController.CommentRequest;
import com.gamerspawn.backend.controller.EventCommentController.CommentResponse;
import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.EventComment;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventCommentRepository;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.util.Optional;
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
class EventCommentControllerTest {

    private static final Long EVENT_ID = 1L;
    private static final Long OTHER_EVENT_ID = 2L;
    private static final Long COMMENT_ID = 10L;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventCommentRepository commentRepository;

    @InjectMocks
    private EventCommentController eventCommentController;

    private final Authentication user1 = new UsernamePasswordAuthenticationToken("user1", null);

    @Test
    @DisplayName("Should update own comment with trimmed content")
    void shouldUpdateOwnCommentWithTrimmedContent() {
        EventComment comment = commentInEvent(EVENT_ID, "user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findByIdAndUserUsername(COMMENT_ID, "user1")).thenReturn(Optional.of(comment));
        when(commentRepository.save(comment)).thenReturn(comment);

        CommentResponse response = eventCommentController.updateComment(
                EVENT_ID, COMMENT_ID, new CommentRequest("  Updated comment  "), user1);

        assertThat(response.content()).isEqualTo("Updated comment");
        assertThat(response.username()).isEqualTo("user1");
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should not update comment written by another user")
    void shouldNotUpdateCommentWrittenByAnotherUser() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findByIdAndUserUsername(COMMENT_ID, "user1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventCommentController.updateComment(
                EVENT_ID, COMMENT_ID, new CommentRequest("Edited by someone else"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(commentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not update comment that belongs to another event")
    void shouldNotUpdateCommentThatBelongsToAnotherEvent() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findByIdAndUserUsername(COMMENT_ID, "user1"))
                .thenReturn(Optional.of(commentInEvent(OTHER_EVENT_ID, "user1")));

        assertThatThrownBy(() -> eventCommentController.updateComment(
                EVENT_ID, COMMENT_ID, new CommentRequest("Updated comment"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(commentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject blank comment without searching for it")
    void shouldRejectBlankCommentWithoutSearchingForIt() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));

        assertThatThrownBy(() -> eventCommentController.updateComment(
                EVENT_ID, COMMENT_ID, new CommentRequest("   "), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(commentRepository);
    }

    private Event eventWithId(Long id) {
        Event event = new Event();
        event.setId(id);
        return event;
    }

    private EventComment commentInEvent(Long eventId, String username) {
        User author = new User();
        author.setUsername(username);

        EventComment comment = new EventComment();
        comment.setId(COMMENT_ID);
        comment.setEvent(eventWithId(eventId));
        comment.setUser(author);
        comment.setContent("Original comment");
        return comment;
    }
}
