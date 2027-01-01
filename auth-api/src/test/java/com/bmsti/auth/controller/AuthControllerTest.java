package com.bmsti.auth.controller;

import com.bmsti.auth.entity.Permission;
import com.bmsti.auth.entity.User;
import com.bmsti.auth.jwt.JwtTokenProvider;
import com.bmsti.auth.repository.PermissionRepository;
import com.bmsti.auth.repository.UserRepository;
import com.bmsti.auth.services.UserService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = "eureka.client.enabled=false",
        includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {JwtTokenProvider.class, UserService.class}))
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private PermissionRepository permissionRepository;

    @BeforeEach
    void setUp() {
        User user = new User(1L, "user", passwordEncoder.encode("secret"), true, true, true, true,
                List.of(new Permission(1L, "Admin")));
        when(userRepository.findByUserName("user")).thenReturn(user);
    }

    @Test
    void returnsTokenForValidCredentials() throws Exception {
        String body = login("user", "secret")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user"))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.token");
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUserName(token)).isEqualTo("user");
    }

    @Test
    void rejectsWrongPassword() throws Exception {
        login("user", "wrong").andExpect(status().isForbidden());
    }

    @Test
    void rejectsUnknownUser() throws Exception {
        login("unknown", "secret").andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpointRejectsAnonymousRequest() throws Exception {
        mockMvc.perform(get("/login/testSecurity")).andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpointAcceptsValidToken() throws Exception {
        String token = jwtTokenProvider.createToken("user", List.of("Admin"));

        mockMvc.perform(get("/login/testSecurity").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("tested"));
    }

    private ResultActions login(String userName, String password) throws Exception {
        return mockMvc.perform(post("/login")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(String.format("{\"userName\":\"%s\",\"password\":\"%s\"}", userName, password)));
    }

}
