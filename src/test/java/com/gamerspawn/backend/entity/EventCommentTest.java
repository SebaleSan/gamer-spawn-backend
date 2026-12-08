package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventCommentTest {

    @Test
    @DisplayName("Should keep content, author, event and dates assigned to the comment")
    void shouldKeepContentAuthorEventAndDatesAssignedToTheComment() {
        Event event = new Event();
        User author = new User();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime updatedAt = createdAt.plusMinutes(5);
        EventComment comment = new EventComment();

        comment.setId(10L);
        comment.setEvent(event);
        comment.setUser(author);
        comment.setContent("Great event");
        comment.setCreatedAt(createdAt);
        comment.setUpdatedAt(updatedAt);

        assertThat(comment.getId()).isEqualTo(10L);
        assertThat(comment.getEvent()).isSameAs(event);
        assertThat(comment.getUser()).isSameAs(author);
        assertThat(comment.getContent()).isEqualTo("Great event");
        assertThat(comment.getCreatedAt()).isEqualTo(createdAt);
        assertThat(comment.getUpdatedAt()).isEqualTo(updatedAt);
    }
}
