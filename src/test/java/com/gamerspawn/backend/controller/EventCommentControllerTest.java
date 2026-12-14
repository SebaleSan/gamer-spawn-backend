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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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

    private final Authentication admin = UsernamePasswordAuthenticationToken.authenticated(
            "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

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

    @Test
    @DisplayName("Should list the comments of an event with their authors")
    void shouldListTheCommentsOfAnEventWithTheirAuthors() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findByEventIdOrderByCreatedAtDesc(EVENT_ID))
                .thenReturn(List.of(commentInEvent(EVENT_ID, "user2"), commentInEvent(EVENT_ID, "user1")));

        List<CommentResponse> comments = eventCommentController.getComments(EVENT_ID);

        assertThat(comments).extracting(CommentResponse::username).containsExactly("user2", "user1");
        assertThat(comments).extracting(CommentResponse::content).containsOnly("Original comment");
    }

    @Test
    @DisplayName("Should not list comments of an event that does not exist")
    void shouldNotListCommentsOfAnEventThatDoesNotExist() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventCommentController.getComments(EVENT_ID))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(commentRepository);
    }

    @Test
    @DisplayName("Should publish comment with trimmed content, its author and the same creation and update time")
    void shouldPublishCommentWithTrimmedContentItsAuthorAndTheSameCreationAndUpdateTime() {
        Event event = eventWithId(EVENT_ID);
        User author = new User();
        author.setUsername("user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("user1")).thenReturn(author);
        when(commentRepository.save(any(EventComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommentResponse response = eventCommentController.createComment(
                EVENT_ID, new CommentRequest("  Great event  "), user1);

        ArgumentCaptor<EventComment> saved = ArgumentCaptor.forClass(EventComment.class);
        verify(commentRepository).save(saved.capture());
        assertThat(saved.getValue().getEvent()).isSameAs(event);
        assertThat(saved.getValue().getUser()).isSameAs(author);
        assertThat(saved.getValue().getCreatedAt()).isNotNull().isEqualTo(saved.getValue().getUpdatedAt());
        assertThat(response.content()).isEqualTo("Great event");
        assertThat(response.username()).isEqualTo("user1");
    }

    @Test
    @DisplayName("Should reject comment longer than 1000 characters before touching the database")
    void shouldRejectCommentLongerThan1000CharactersBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> eventCommentController.createComment(
                EVENT_ID, new CommentRequest("a".repeat(1001)), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(eventRepository, userRepository, commentRepository);
    }

    @Test
    @DisplayName("Should accept a comment of exactly 1000 characters")
    void shouldAcceptACommentOfExactly1000Characters() {
        User author = new User();
        author.setUsername("user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(userRepository.findByUsername("user1")).thenReturn(author);
        when(commentRepository.save(any(EventComment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommentResponse response = eventCommentController.createComment(
                EVENT_ID, new CommentRequest("a".repeat(1000)), user1);

        assertThat(response.content()).hasSize(1000);
    }

    @Test
    @DisplayName("Should reject a missing comment body or content")
    void shouldRejectAMissingCommentBodyOrContent() {
        assertThatThrownBy(() -> eventCommentController.createComment(EVENT_ID, null, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> eventCommentController.createComment(EVENT_ID, new CommentRequest(null), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(commentRepository);
    }

    @Test
    @DisplayName("Should not publish comment without an authenticated user")
    void shouldNotPublishCommentWithoutAnAuthenticatedUser() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));

        assertThatThrownBy(() -> eventCommentController.createComment(
                EVENT_ID, new CommentRequest("Great event"), null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(commentRepository);
    }

    @Test
    @DisplayName("Should let the author delete their own comment")
    void shouldLetTheAuthorDeleteTheirOwnComment() {
        EventComment comment = commentInEvent(EVENT_ID, "user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

        eventCommentController.deleteComment(EVENT_ID, COMMENT_ID, user1);

        verify(commentRepository).delete(comment);
    }

    @Test
    @DisplayName("Should let an admin delete any comment to moderate offensive content")
    void shouldLetAnAdminDeleteAnyCommentToModerateOffensiveContent() {
        EventComment comment = commentInEvent(EVENT_ID, "user2");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

        eventCommentController.deleteComment(EVENT_ID, COMMENT_ID, admin);

        verify(commentRepository).delete(comment);
    }

    @Test
    @DisplayName("Should not let a regular user delete a comment written by someone else")
    void shouldNotLetARegularUserDeleteACommentWrittenBySomeoneElse() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(commentInEvent(EVENT_ID, "user2")));

        assertThatThrownBy(() -> eventCommentController.deleteComment(EVENT_ID, COMMENT_ID, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(commentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should not delete a comment through another event, even as admin")
    void shouldNotDeleteACommentThroughAnotherEventEvenAsAdmin() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(commentInEvent(OTHER_EVENT_ID, "user2")));

        assertThatThrownBy(() -> eventCommentController.deleteComment(EVENT_ID, COMMENT_ID, admin))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(commentRepository, never()).delete(any());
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
