package com.gamerspawn.backend.config;

import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.EventMedia;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventMediaRepository;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final String EVENTS_FILE = "seed/events.json";

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final EventMediaRepository eventMediaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JsonMapper jsonMapper;
    private final String adminPassword;
    private final String user1Password;
    private final String user2Password;

    public DataSeeder(
            UserRepository userRepository,
            EventRepository eventRepository,
            EventMediaRepository eventMediaRepository,
            PasswordEncoder passwordEncoder,
            JsonMapper jsonMapper,
            @Value("${app.seed.admin-password}") String adminPassword,
            @Value("${app.seed.user1-password}") String user1Password,
            @Value("${app.seed.user2-password}") String user2Password) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.eventMediaRepository = eventMediaRepository;
        this.passwordEncoder = passwordEncoder;
        this.jsonMapper = jsonMapper;
        this.adminPassword = adminPassword;
        this.user1Password = user1Password;
        this.user2Password = user2Password;
    }

    record SeedEvent(
            String title,
            LocalDate eventDate,
            LocalTime eventTime,
            String location,
            String accessLink,
            String eventType,
            String videoGame,
            String category,
            String country,
            String city,
            String modality,
            String description,
            String organizer,
            String participationRequirements,
            String registrationInformation,
            String imageUrl) {
    }

    @Override
    public void run(ApplicationArguments args) {
        createUserIfAbsent("admin", "admin@correo.cl", adminPassword, "ROLE_ADMIN");
        createUserIfAbsent("user1", "user1@correo.cl", user1Password, "ROLE_USER");
        createUserIfAbsent("user2", "user2@correo.cl", user2Password, "ROLE_USER");

        List<Event> existingEvents = toList(eventRepository.findAll());
        for (SeedEvent seedEvent : readSeedEvents()) {
            createEventIfAbsent(seedEvent, existingEvents);
        }
    }

    private void createUserIfAbsent(String username, String email, String password, String role) {
        if (userRepository.findByUsername(username) != null) {
            return;
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("The seed password for " + username + " must not be blank.");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        userRepository.save(user);
    }

    private List<SeedEvent> readSeedEvents() {
        try (InputStream input = new ClassPathResource(EVENTS_FILE).getInputStream()) {
            return List.of(jsonMapper.readValue(input, SeedEvent[].class));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read " + EVENTS_FILE, exception);
        }
    }

    private void createEventIfAbsent(SeedEvent seedEvent, List<Event> existingEvents) {
        Event event = existingEvents.stream()
                .filter(existing -> seedEvent.title().equals(existing.getTitle()))
                .findFirst()
                .orElseGet(Event::new);

        event.setTitle(seedEvent.title());
        event.setEventDate(seedEvent.eventDate());
        event.setEventTime(seedEvent.eventTime());
        event.setLocation(seedEvent.location());
        event.setAccessLink(seedEvent.accessLink());
        event.setEventType(seedEvent.eventType());
        event.setVideoGame(seedEvent.videoGame());
        event.setCategory(seedEvent.category());
        event.setCountry(seedEvent.country());
        event.setCity(seedEvent.city());
        event.setModality(seedEvent.modality());
        event.setDescription(seedEvent.description());
        event.setOrganizer(seedEvent.organizer());
        event.setParticipationRequirements(seedEvent.participationRequirements());
        event.setRegistrationInformation(seedEvent.registrationInformation());
        event.setImageUrl(seedEvent.imageUrl());

        Event savedEvent = eventRepository.save(event);
        createPhotoIfAbsent(savedEvent, seedEvent.imageUrl());
    }

    private void createPhotoIfAbsent(Event event, String url) {
        if (eventMediaRepository.existsByEventIdAndUrl(event.getId(), url)) {
            return;
        }

        EventMedia photo = new EventMedia();
        photo.setEvent(event);
        photo.setType(EventMedia.MediaType.PHOTO);
        photo.setUrl(url);
        photo.setCreatedAt(LocalDateTime.now());
        eventMediaRepository.save(photo);
    }

    private static List<Event> toList(Iterable<Event> events) {
        List<Event> list = new ArrayList<>();
        events.forEach(list::add);
        return list;
    }
}
