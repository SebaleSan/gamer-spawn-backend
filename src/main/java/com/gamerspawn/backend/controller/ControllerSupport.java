package com.gamerspawn.backend.controller;

import com.gamerspawn.backend.entity.Event;
import com.gamerspawn.backend.entity.User;
import com.gamerspawn.backend.repository.EventRepository;
import com.gamerspawn.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

final class ControllerSupport {

    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    private ControllerSupport() {
    }

    static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    static Event requireEvent(EventRepository eventRepository, Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> notFound("Evento no encontrado."));
    }

    static User requireUser(UserRepository userRepository, Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no autenticado.");
        }

        User user = userRepository.findByUsername(authentication.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado.");
        }
        return user;
    }

    static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(ADMIN_ROLE::equals);
    }
}
