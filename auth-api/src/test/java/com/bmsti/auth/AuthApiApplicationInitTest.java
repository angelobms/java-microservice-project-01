package com.bmsti.auth;

import com.bmsti.auth.entity.Permission;
import com.bmsti.auth.entity.User;
import com.bmsti.auth.repository.PermissionRepository;
import com.bmsti.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthApiApplicationInitTest {

    private static final String ADMIN_USER = "angelobms";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @Test
    void createsAdminUserAndPermissionOnFirstRun() throws Exception {
        Permission saved = new Permission(1L, "Admin");
        when(permissionRepository.save(new Permission(null, "Admin"))).thenReturn(saved);
        when(passwordEncoder.encode(any())).thenReturn("hash");

        runInit();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User user = captor.getValue();
        assertThat(user.getUsername()).isEqualTo(ADMIN_USER);
        assertThat(user.getPassword()).isEqualTo("hash");
        assertThat(user.getPermissions()).containsExactly(saved);
        assertThat(user.isEnabled()).isTrue();
    }

    @Test
    void keepsExistingAdminUserAndPermission() throws Exception {
        when(permissionRepository.findByDescription("Admin")).thenReturn(new Permission(1L, "Admin"));
        when(userRepository.findByUserName(ADMIN_USER)).thenReturn(new User());

        runInit();

        verify(permissionRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    private void runInit() throws Exception {
        new AuthApiApplication().init(userRepository, permissionRepository, passwordEncoder).run();
    }

}
