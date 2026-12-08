package com.gamerspawn.backend.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

class UserTest {

    @Test
    @DisplayName("Should return its role as the only authority")
    void shouldReturnItsRoleAsTheOnlyAuthority() {
        User user = new User();
        user.setRole("ROLE_ADMIN");

        assertThat(user.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    @DisplayName("Should be enabled and unlocked so it can log in")
    void shouldBeEnabledAndUnlockedSoItCanLogIn() {
        User user = new User();

        assertThat(user.isEnabled()).isTrue();
        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isCredentialsNonExpired()).isTrue();
    }
}
