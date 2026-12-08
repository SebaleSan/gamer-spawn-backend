package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventMediaTest {

    @Test
    @DisplayName("Should keep type, url, event and uploader assigned to the media")
    void shouldKeepTypeUrlEventAndUploaderAssignedToTheMedia() {
        Event event = new Event();
        User uploader = new User();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        EventMedia media = new EventMedia();

        media.setId(5L);
        media.setEvent(event);
        media.setUser(uploader);
        media.setType(EventMedia.MediaType.VIDEO);
        media.setUrl("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ");
        media.setCreatedAt(createdAt);

        assertThat(media.getId()).isEqualTo(5L);
        assertThat(media.getEvent()).isSameAs(event);
        assertThat(media.getUser()).isSameAs(uploader);
        assertThat(media.getType()).isEqualTo(EventMedia.MediaType.VIDEO);
        assertThat(media.getUrl()).isEqualTo("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ");
        assertThat(media.getCreatedAt()).isEqualTo(createdAt);
    }
}
