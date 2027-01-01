package com.bmsti.auth.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserTest {

    private final User user = new User(1L, "user", "hash", true, false, true, false,
            List.of(new Permission(1L, "Admin"), new Permission(2L, "Manager")));

    @Test
    void exposesPermissionDescriptionsAsRoles() {
        assertThat(user.getRoles()).containsExactly("Admin", "Manager");
    }

    @Test
    void exposesPermissionsAsAuthorities() {
        assertThat(user.getAuthorities()).extracting("authority").containsExactly("Admin", "Manager");
    }

    @Test
    void exposesUserDetails() {
        assertThat(user.getUsername()).isEqualTo("user");
        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isAccountNonLocked()).isFalse();
        assertThat(user.isCredentialsNonExpired()).isTrue();
        assertThat(user.isEnabled()).isFalse();
    }

}
