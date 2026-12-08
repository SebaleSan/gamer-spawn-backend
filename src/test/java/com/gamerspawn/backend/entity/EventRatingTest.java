package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventRatingTest {

    @Test
    @DisplayName("Should keep score, author, event and dates assigned to the rating")
    void shouldKeepScoreAuthorEventAndDatesAssignedToTheRating() {
        Event event = new Event();
        User author = new User();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime updatedAt = createdAt.plusDays(1);
        EventRating rating = new EventRating();

        rating.setId(7L);
        rating.setEvent(event);
        rating.setUser(author);
        rating.setScore(4);
        rating.setCreatedAt(createdAt);
        rating.setUpdatedAt(updatedAt);

        assertThat(rating.getId()).isEqualTo(7L);
        assertThat(rating.getEvent()).isSameAs(event);
        assertThat(rating.getUser()).isSameAs(author);
        assertThat(rating.getScore()).isEqualTo(4);
        assertThat(rating.getCreatedAt()).isEqualTo(createdAt);
        assertThat(rating.getUpdatedAt()).isEqualTo(updatedAt);
    }
}
