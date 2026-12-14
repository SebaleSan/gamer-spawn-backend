package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventRatingTest {

    @Test
    @DisplayName("Should allow only one rating per user and event so the average cannot be inflated")
    void shouldAllowOnlyOneRatingPerUserAndEventSoTheAverageCannotBeInflated() {
        UniqueConstraint[] constraints = EventRating.class.getAnnotation(Table.class).uniqueConstraints();

        assertThat(constraints).singleElement()
                .satisfies(constraint -> assertThat(constraint.columnNames())
                        .containsExactlyInAnyOrder("event_id", "user_id"));
    }

    @Test
    @DisplayName("Should require the event, the user and the score of every rating")
    void shouldRequireTheEventTheUserAndTheScoreOfEveryRating() throws NoSuchFieldException {
        assertThat(EventRating.class.getDeclaredField("event").getAnnotation(ManyToOne.class).optional()).isFalse();
        assertThat(EventRating.class.getDeclaredField("event").getAnnotation(JoinColumn.class).nullable()).isFalse();
        assertThat(EventRating.class.getDeclaredField("user").getAnnotation(ManyToOne.class).optional()).isFalse();
        assertThat(EventRating.class.getDeclaredField("user").getAnnotation(JoinColumn.class).nullable()).isFalse();
        assertThat(EventRating.class.getDeclaredField("score").getAnnotation(Column.class).nullable()).isFalse();
    }
}
