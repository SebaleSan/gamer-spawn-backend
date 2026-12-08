package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EventTest {

    private static final String PASSWORD_HASH = "$2a$10$storedPasswordHash";

    @Test
    @DisplayName("Should keep the creator available for ownership checks")
    void shouldKeepTheCreatorAvailableForOwnershipChecks() {
        User creator = userNamed("user1");
        Event event = new Event();

        event.setCreatedBy(creator);

        assertThat(event.getCreatedBy()).isSameAs(creator);
    }

    @Test
    @DisplayName("Should not expose the creator or its password when serialized to JSON")
    void shouldNotExposeTheCreatorOrItsPasswordWhenSerializedToJson() {
        Event event = new Event();
        event.setTitle("Game Jam Chile");
        event.setEventDate(LocalDate.of(2026, 12, 13));
        event.setCreatedBy(userNamed("user1"));

        String json = JsonMapper.builder().build().writeValueAsString(event);

        assertThat(json)
                .contains("\"title\":\"Game Jam Chile\"")
                .doesNotContain("createdBy")
                .doesNotContain(PASSWORD_HASH);
    }

    private User userNamed(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(PASSWORD_HASH);
        user.setRole("ROLE_USER");
        return user;
    }
}
