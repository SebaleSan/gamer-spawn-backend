package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventMediaTest {

    private static final int MAX_URL_LENGTH = 500;

    @Test
    @DisplayName("Should store the media type by name so reordering the enum cannot change saved media")
    void shouldStoreTheMediaTypeByNameSoReorderingTheEnumCannotChangeSavedMedia() throws NoSuchFieldException {
        Enumerated type = EventMedia.class.getDeclaredField("type").getAnnotation(Enumerated.class);

        assertThat(type.value()).isEqualTo(EnumType.STRING);
        assertThat(EventMedia.MediaType.values()).containsExactly(EventMedia.MediaType.PHOTO, EventMedia.MediaType.VIDEO);
    }

    @Test
    @DisplayName("Should store urls up to 500 characters, the same limit the media validation accepts")
    void shouldStoreUrlsUpTo500CharactersTheSameLimitTheMediaValidationAccepts() throws NoSuchFieldException {
        Column url = EventMedia.class.getDeclaredField("url").getAnnotation(Column.class);

        assertThat(url.length()).isEqualTo(MAX_URL_LENGTH);
        assertThat(url.nullable()).isFalse();
    }

    @Test
    @DisplayName("Should require an event but allow media without uploader for the seeded photos")
    void shouldRequireAnEventButAllowMediaWithoutUploaderForTheSeededPhotos() throws NoSuchFieldException {
        assertThat(EventMedia.class.getDeclaredField("event").getAnnotation(ManyToOne.class).optional()).isFalse();
        assertThat(EventMedia.class.getDeclaredField("event").getAnnotation(JoinColumn.class).nullable()).isFalse();
        assertThat(EventMedia.class.getDeclaredField("user").getAnnotation(ManyToOne.class).optional()).isTrue();
    }
}
