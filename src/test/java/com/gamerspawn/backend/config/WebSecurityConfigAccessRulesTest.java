package com.gamerspawn.backend.config;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gamerspawn.backend.controller.EventController;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = EventController.class)
@Import(WebSecurityConfig.class)
@TestPropertySource(properties = "jwt.secret=" + WebSecurityConfigAccessRulesTest.SECRET)
class WebSecurityConfigAccessRulesTest {

    static final String SECRET = "test-secret-key-with-at-least-32-bytes";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventRepository eventRepository;

    @MockitoBean
    private UserRepository userRepository;

    private final JWTAuthenticationConfig tokens = new JWTAuthenticationConfig(SECRET);

    @Test
    @DisplayName("Should let anonymous visitors list public events")
    void shouldLetAnonymousVisitorsListPublicEvents() throws Exception {
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(List.of());

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should let anonymous visitors reach login and register")
    void shouldLetAnonymousVisitorsReachLoginAndRegister() throws Exception {
        mockMvc.perform(post("/login"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/register"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should reject private endpoints without a token")
    void shouldRejectPrivateEndpointsWithoutAToken() throws Exception {
        mockMvc.perform(get("/api/private/events"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should allow private endpoints with a valid token")
    void shouldAllowPrivateEndpointsWithAValidToken() throws Exception {
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(List.of());

        mockMvc.perform(get("/api/private/events")
                        .header("Authorization", "Bearer " + tokenFor("user1", "ROLE_USER")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should reject a token signed with another key")
    void shouldRejectATokenSignedWithAnotherKey() throws Exception {
        String forged = new JWTAuthenticationConfig("another-secret-key-with-at-least-32-bytes")
                .getJWTToken(User.withUsername("admin").password("unused").authorities("ROLE_ADMIN").build());

        mockMvc.perform(get("/api/private/events").header("Authorization", "Bearer " + forged))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should keep admin routes closed to regular users")
    void shouldKeepAdminRoutesClosedToRegularUsers() throws Exception {
        mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", "Bearer " + tokenFor("user1", "ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should open admin routes to admins")
    void shouldOpenAdminRoutesToAdmins() throws Exception {
        mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", "Bearer " + tokenFor("admin", "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    private String tokenFor(String username, String role) {
        return tokens.getJWTToken(User.withUsername(username).password("unused").authorities(role).build());
    }
}
