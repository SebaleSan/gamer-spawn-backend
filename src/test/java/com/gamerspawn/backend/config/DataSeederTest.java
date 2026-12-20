package com.gamerspawn.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventMediaRepository;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventMediaRepository eventMediaRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private DataSeeder dataSeeder;

    @BeforeEach
    void createSeeder() {
        dataSeeder = new DataSeeder(
                userRepository,
                eventRepository,
                eventMediaRepository,
                passwordEncoder,
                JsonMapper.builder().build(),
                "admin-secret",
                "user1-secret",
                "user2-secret");
        lenient().when(eventRepository.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Should create missing users with encoded passwords and their roles")
    void shouldCreateMissingUsersWithEncodedPasswordsAndTheirRoles() {
        when(passwordEncoder.encode(anyString())).thenAnswer(invocation -> "encoded-" + invocation.getArgument(0));
        ArgumentCaptor<User> savedUsers = ArgumentCaptor.forClass(User.class);

        dataSeeder.run(null);

        verify(userRepository, times(3)).save(savedUsers.capture());
        assertThat(savedUsers.getAllValues())
                .extracting(User::getUsername, User::getPassword, User::getRole)
                .containsExactly(
                        tuple("admin", "encoded-admin-secret", "ROLE_ADMIN"),
                        tuple("user1", "encoded-user1-secret", "ROLE_USER"),
                        tuple("user2", "encoded-user2-secret", "ROLE_USER"));
    }

    @Test
    @DisplayName("Should not create users that already exist")
    void shouldNotCreateUsersThatAlreadyExist() {
        when(userRepository.findByUsername(anyString())).thenReturn(new User());

        dataSeeder.run(null);

        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("Should update existing event instead of creating a duplicate")
    void shouldUpdateExistingEventInsteadOfCreatingADuplicate() {
        Event existingEvent = new Event();
        existingEvent.setId(3L);
        existingEvent.setTitle("Game Jam Chile");
        existingEvent.setDescription("Old description");
        when(eventRepository.findAll()).thenReturn(List.of(existingEvent));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");

        dataSeeder.run(null);

        verify(eventRepository).save(existingEvent);
        assertThat(existingEvent.getId()).isEqualTo(3L);
        assertThat(existingEvent.getDescription()).isNotEqualTo("Old description");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    @DisplayName("Should refuse to create a seed user without a configured password")
    void shouldRefuseToCreateASeedUserWithoutAConfiguredPassword(String missingPassword) {
        DataSeeder seeder = new DataSeeder(
                userRepository,
                eventRepository,
                eventMediaRepository,
                passwordEncoder,
                JsonMapper.builder().build(),
                missingPassword,
                "user1-secret",
                "user2-secret");

        assertThatThrownBy(() -> seeder.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("admin");
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, eventRepository, eventMediaRepository);
    }

    @Test
    @DisplayName("Should create one photo per seeded event when it is missing")
    void shouldCreateOnePhotoPerSeededEventWhenItIsMissing() {
        dataSeeder.run(null);

        verify(eventRepository, times(7)).save(any(Event.class));
        verify(eventMediaRepository, times(7)).save(any());
    }

    @Test
    @DisplayName("Should not duplicate seeded photos that already exist")
    void shouldNotDuplicateSeededPhotosThatAlreadyExist() {
        when(eventMediaRepository.existsByEventIdAndUrl(any(), anyString())).thenReturn(true);

        dataSeeder.run(null);

        verify(eventRepository, times(7)).save(any(Event.class));
        verify(eventMediaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should fail with a clear error when the seed events file cannot be read")
    void shouldFailWithAClearErrorWhenTheSeedEventsFileCannotBeRead() {
        try (MockedConstruction<ClassPathResource> ignored = mockConstruction(ClassPathResource.class,
                (resource, context) -> when(resource.getInputStream()).thenThrow(new IOException("disk error")))) {
            assertThatThrownBy(() -> dataSeeder.run(null))
                    .isInstanceOf(UncheckedIOException.class)
                    .hasMessageContaining("seed/events.json")
                    .hasRootCauseMessage("disk error");
        }
        verify(eventRepository, never()).save(any());
    }
}
