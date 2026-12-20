package com.gamerspawn.backend.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gamerspawn.backend.controller.EventController;
import com.gamerspawn.backend.controller.LoginController;
import com.gamerspawn.backend.controller.RegisterController;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import com.gamerspawn.backend.service.MyUserDetailsService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {EventController.class, LoginController.class, RegisterController.class})
@Import({WebSecurityConfig.class, JWTAuthenticationConfig.class})
@TestPropertySource(properties = "jwt.secret=" + WebSecurityConfigAccessRulesTest.SECRET)
class WebSecurityConfigAccessRulesTest {

    static final String SECRET = "test-secret-key-with-at-least-32-bytes";
    private static final String PASSWORD = "Sup3rSecret!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EventRepository eventRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private MyUserDetailsService userDetailsService;

    private final JWTAuthenticationConfig tokens = new JWTAuthenticationConfig(SECRET);

    @Test
    @DisplayName("Should let anonymous visitors list public events")
    void shouldLetAnonymousVisitorsListPublicEvents() throws Exception {
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(List.of());

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should send a restrictive content security policy on every response")
    void shouldSendARestrictiveContentSecurityPolicyOnEveryResponse() throws Exception {
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(List.of());

        mockMvc.perform(get("/api/events"))
                .andExpect(header().string("Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'; form-action 'none'"));
        mockMvc.perform(get("/api/private/events"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'; form-action 'none'"));
    }

    @Test
    @DisplayName("Should issue a token on login that opens the private endpoints")
    void shouldIssueATokenOnLoginThatOpensThePrivateEndpoints() throws Exception {
        when(userDetailsService.loadUserByUsername("user1")).thenReturn(User.withUsername("user1")
                .password(passwordEncoder.encode(PASSWORD))
                .authorities("ROLE_USER")
                .build());
        when(eventRepository.findAllByOrderByEventDateAsc()).thenReturn(List.of());

        String token = mockMvc.perform(post("/login").param("user", "user1").param("encryptedPass", PASSWORD))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(get("/api/private/events").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should answer a wrong password and an unknown user with the same 401 so accounts cannot be guessed")
    void shouldAnswerAWrongPasswordAndAnUnknownUserWithTheSame401SoAccountsCannotBeGuessed() throws Exception {
        when(userDetailsService.loadUserByUsername("user1")).thenReturn(User.withUsername("user1")
                .password(passwordEncoder.encode(PASSWORD))
                .authorities("ROLE_USER")
                .build());
        when(userDetailsService.loadUserByUsername("ghost")).thenThrow(new UsernameNotFoundException("ghost"));

        mockMvc.perform(post("/login").param("user", "user1").param("encryptedPass", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Credenciales inválidas"));
        mockMvc.perform(post("/login").param("user", "ghost").param("encryptedPass", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Credenciales inválidas"));
    }

    @Test
    @DisplayName("Should let anonymous visitors register a new account")
    void shouldLetAnonymousVisitorsRegisterANewAccount() throws Exception {
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newplayer\",\"email\":\"newplayer@correo.cl\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());

        verify(userRepository).save(any());
    }

    @Test
    @DisplayName("Should reject private endpoints without a token")
    void shouldRejectPrivateEndpointsWithoutAToken() throws Exception {
        mockMvc.perform(get("/api/private/events"))
                .andExpect(status().isForbidden());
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
    @DisplayName("Should not block admins on admin routes")
    void shouldNotBlockAdminsOnAdminRoutes() throws Exception {
        mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", "Bearer " + tokenFor("admin", "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    private String tokenFor(String username, String role) {
        return tokens.getJWTToken(User.withUsername(username).password("unused").authorities(role).build());
    }
}
