package com.gamerspawn.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.gamerspawn.backend.controller.EventMediaController.MediaRequest;
import com.gamerspawn.backend.controller.EventMediaController.MediaResponse;
import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.EventMedia;
import com.gamerspawn.backend.entity.EventMedia.MediaType;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventMediaRepository;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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
class EventMediaControllerTest {

    private static final Long EVENT_ID = 1L;
    private static final Long MEDIA_ID = 20L;
    private static final String PHOTO_URL = "https://i.imgur.com/a.jpg";
    private static final String EMBED = "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ";

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventMediaRepository mediaRepository;

    @InjectMocks
    private EventMediaController eventMediaController;

    private final Authentication user1 = new UsernamePasswordAuthenticationToken("user1", null);

    private final Authentication admin = UsernamePasswordAuthenticationToken.authenticated(
            "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

    @Test
    @DisplayName("Should accept an https photo url and trim it")
    void shouldAcceptAnHttpsPhotoUrlAndTrimIt() {
        assertThat(EventMediaController.normalizeUrl(MediaType.PHOTO, "  " + PHOTO_URL + " "))
                .isEqualTo(PHOTO_URL);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://youtube.com/shorts/dQw4w9WgXcQ",
            "https://m.youtube.com/embed/dQw4w9WgXcQ"
    })
    @DisplayName("Should convert every YouTube link format to a privacy friendly embed url")
    void shouldConvertEveryYoutubeLinkFormatToAPrivacyFriendlyEmbedUrl(String youtubeLink) {
        assertThat(EventMediaController.normalizeUrl(MediaType.VIDEO, youtubeLink)).isEqualTo(EMBED);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "PHOTO, javascript:alert(1)",
            "PHOTO, data:image/png;base64,AAAA",
            "PHOTO, http://example.com/a.jpg",
            "PHOTO, https://example.com/a.jpg",
            "PHOTO, https://user@example.com/a.jpg",
            "VIDEO, https://vimeo.com/123456",
            "VIDEO, https://www.youtube.com/watch?v=short",
            "VIDEO, https://www.youtube.com/playlist?list=abc",
            "VIDEO, https://youtu.be",
            "VIDEO, https://evil.com/watch?v=dQw4w9WgXcQ"
    })
    @DisplayName("Should reject unsafe or invalid media urls")
    void shouldRejectUnsafeOrInvalidMediaUrls(MediaType type, String url) {
        assertThatThrownBy(() -> EventMediaController.normalizeUrl(type, url))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Should accept a url of exactly 500 characters and reject one character more")
    void shouldAcceptAUrlOfExactly500CharactersAndRejectOneCharacterMore() {
        String prefix = "https://i.imgur.com/";
        String longestAllowed = prefix + "a".repeat(500 - prefix.length());

        assertThat(EventMediaController.normalizeUrl(MediaType.PHOTO, longestAllowed)).hasSize(500);
        assertThatThrownBy(() -> EventMediaController.normalizeUrl(MediaType.PHOTO, longestAllowed + "a"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Should reject a blank media url")
    void shouldRejectABlankMediaUrl() {
        assertThatThrownBy(() -> EventMediaController.normalizeUrl(MediaType.PHOTO, " "))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    @DisplayName("Should list the media of an event with the username of who uploaded it")
    void shouldListTheMediaOfAnEventWithTheUsernameOfWhoUploadedIt() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(mediaRepository.findByEventIdOrderByCreatedAtAsc(EVENT_ID))
                .thenReturn(List.of(mediaUploadedBy(null), mediaUploadedBy("user1")));

        List<MediaResponse> media = eventMediaController.getMedia(EVENT_ID);

        assertThat(media).extracting(MediaResponse::username).containsExactly(null, "user1");
        assertThat(media).extracting(MediaResponse::url).containsOnly(PHOTO_URL);
    }

    @Test
    @DisplayName("Should not list media of an event that does not exist")
    void shouldNotListMediaOfAnEventThatDoesNotExist() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventMediaController.getMedia(EVENT_ID))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(mediaRepository);
    }

    @Test
    @DisplayName("Should add a YouTube video as an embed url owned by the authenticated user")
    void shouldAddAYoutubeVideoAsAnEmbedUrlOwnedByTheAuthenticatedUser() {
        Event event = eventWithId(EVENT_ID);
        User uploader = userNamed("user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(userRepository.findByUsername("user1")).thenReturn(uploader);
        when(mediaRepository.save(any(EventMedia.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MediaResponse response = eventMediaController.addMedia(
                EVENT_ID, new MediaRequest(MediaType.VIDEO, "https://youtu.be/dQw4w9WgXcQ"), user1);

        ArgumentCaptor<EventMedia> saved = ArgumentCaptor.forClass(EventMedia.class);
        verify(mediaRepository).save(saved.capture());
        assertThat(saved.getValue().getEvent()).isSameAs(event);
        assertThat(saved.getValue().getUser()).isSameAs(uploader);
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
        assertThat(response.type()).isEqualTo(MediaType.VIDEO);
        assertThat(response.url()).isEqualTo(EMBED);
        assertThat(response.username()).isEqualTo("user1");
    }

    @Test
    @DisplayName("Should reject media without a type before touching the database")
    void shouldRejectMediaWithoutATypeBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> eventMediaController.addMedia(EVENT_ID, null, user1))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> eventMediaController.addMedia(EVENT_ID, new MediaRequest(null, PHOTO_URL), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(eventRepository, userRepository, mediaRepository);
    }

    @Test
    @DisplayName("Should reject an unsafe url before touching the database")
    void shouldRejectAnUnsafeUrlBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> eventMediaController.addMedia(
                EVENT_ID, new MediaRequest(MediaType.PHOTO, "javascript:alert(1)"), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(eventRepository, userRepository, mediaRepository);
    }

    @Test
    @DisplayName("Should not add media when the authenticated user no longer exists")
    void shouldNotAddMediaWhenTheAuthenticatedUserNoLongerExists() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(userRepository.findByUsername("user1")).thenReturn(null);

        assertThatThrownBy(() -> eventMediaController.addMedia(
                EVENT_ID, new MediaRequest(MediaType.PHOTO, PHOTO_URL), user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(mediaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should let the uploader delete their own media")
    void shouldLetTheUploaderDeleteTheirOwnMedia() {
        EventMedia media = mediaUploadedBy("user1");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(mediaRepository.findByIdAndEventId(MEDIA_ID, EVENT_ID)).thenReturn(Optional.of(media));

        eventMediaController.deleteMedia(EVENT_ID, MEDIA_ID, user1);

        verify(mediaRepository).delete(media);
    }

    @Test
    @DisplayName("Should let an admin delete media uploaded by anyone")
    void shouldLetAnAdminDeleteMediaUploadedByAnyone() {
        EventMedia media = mediaUploadedBy("user2");
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(mediaRepository.findByIdAndEventId(MEDIA_ID, EVENT_ID)).thenReturn(Optional.of(media));

        eventMediaController.deleteMedia(EVENT_ID, MEDIA_ID, admin);

        verify(mediaRepository).delete(media);
    }

    @Test
    @DisplayName("Should not let a regular user delete media uploaded by someone else or by the system")
    void shouldNotLetARegularUserDeleteMediaUploadedBySomeoneElseOrByTheSystem() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(mediaRepository.findByIdAndEventId(MEDIA_ID, EVENT_ID))
                .thenReturn(Optional.of(mediaUploadedBy("user2")))
                .thenReturn(Optional.of(mediaUploadedBy(null)));

        assertThatThrownBy(() -> eventMediaController.deleteMedia(EVENT_ID, MEDIA_ID, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> eventMediaController.deleteMedia(EVENT_ID, MEDIA_ID, user1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(mediaRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should not delete media that does not belong to the event")
    void shouldNotDeleteMediaThatDoesNotBelongToTheEvent() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(eventWithId(EVENT_ID)));
        when(mediaRepository.findByIdAndEventId(MEDIA_ID, EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventMediaController.deleteMedia(EVENT_ID, MEDIA_ID, admin))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(mediaRepository, never()).delete(any());
    }

    private Event eventWithId(Long id) {
        Event event = new Event();
        event.setId(id);
        return event;
    }

    private User userNamed(String username) {
        User user = new User();
        user.setUsername(username);
        return user;
    }

    private EventMedia mediaUploadedBy(String username) {
        EventMedia media = new EventMedia();
        media.setId(MEDIA_ID);
        media.setEvent(eventWithId(EVENT_ID));
        media.setUser(username == null ? null : userNamed(username));
        media.setType(MediaType.PHOTO);
        media.setUrl(PHOTO_URL);
        media.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        return media;
    }
}
