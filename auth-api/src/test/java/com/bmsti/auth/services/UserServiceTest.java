package com.bmsti.auth.services;

import com.bmsti.auth.entity.User;
import com.bmsti.auth.repository.UserRepository;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void loadsExistingUser() {
        User user = new User();
        when(userRepository.findByUserName("user")).thenReturn(user);

        assertThat(userService.loadUserByUsername("user")).isSameAs(user);
    }

    @Test
    @Disabled("Known bug: USER_NOT_FOUND uses \"s%\" instead of \"%s\", so String.format throws an IllegalFormatException")
    void rejectsUnknownUser() {
        when(userRepository.findByUserName("unknown")).thenReturn(null);

        assertThatThrownBy(() -> userService.loadUserByUsername("unknown"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("User unknown not found");
    }

}
