package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventCommentTest {

    private static final int MAX_COMMENT_LENGTH = 1000;

    @Test
    @DisplayName("Should store up to 1000 characters, the same limit the comment validation accepts")
    void shouldStoreUpTo1000CharactersTheSameLimitTheCommentValidationAccepts() throws NoSuchFieldException {
        Column content = EventComment.class.getDeclaredField("content").getAnnotation(Column.class);

        assertThat(content.length()).isEqualTo(MAX_COMMENT_LENGTH);
        assertThat(content.nullable()).isFalse();
    }

    @Test
    @DisplayName("Should tie every comment to an event and to its author")
    void shouldTieEveryCommentToAnEventAndToItsAuthor() throws NoSuchFieldException {
        assertThat(EventComment.class.getDeclaredField("event").getAnnotation(ManyToOne.class).optional()).isFalse();
        assertThat(EventComment.class.getDeclaredField("event").getAnnotation(JoinColumn.class).nullable()).isFalse();
        assertThat(EventComment.class.getDeclaredField("user").getAnnotation(ManyToOne.class).optional()).isFalse();
        assertThat(EventComment.class.getDeclaredField("user").getAnnotation(JoinColumn.class).nullable()).isFalse();
    }

    @Test
    @DisplayName("Should keep creation and update dates mandatory to track edits")
    void shouldKeepCreationAndUpdateDatesMandatoryToTrackEdits() throws NoSuchFieldException {
        assertThat(EventComment.class.getDeclaredField("createdAt").getAnnotation(Column.class).nullable()).isFalse();
        assertThat(EventComment.class.getDeclaredField("updatedAt").getAnnotation(Column.class).nullable()).isFalse();
    }
}
