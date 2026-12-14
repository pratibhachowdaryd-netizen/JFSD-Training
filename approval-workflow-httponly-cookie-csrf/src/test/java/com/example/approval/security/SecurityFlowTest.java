package com.example.approval.security;

import com.example.approval.controller.UserController;
import com.example.approval.exception.GlobalExceptionHandler;
import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.UserRepository;
import com.example.approval.service.UserService;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=VGVzdFNlY3JldEtleUZvckxvY2FsRGV2ZWxvcG1lbnRPbmx5MTIzNDU2Nzg5MDEyMzQ1Njc4OTA=",
        "app.jwt.expiration-ms=3600000",
        "app.cookie.secure=false"
})
class SecurityFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @MockitoBean
    private UserService userService;

    @Test
    void inactiveUserCookieIsRejectedWith401() throws Exception {
        User suresh = new User();
        suresh.setId("u-inactive");
        suresh.setEmail("suresh@approvalflow.test");
        suresh.setRole(Role.USER);
        suresh.setActive(false);

        UserPrincipal principal = new UserPrincipal(suresh);
        assertFalse(principal.isEnabled());

        String token = jwtService.generateToken(principal);
        when(userDetailsService.loadById("u-inactive")).thenReturn(principal);

        mockMvc.perform(get("/api/users/me").cookie(new Cookie("accessToken", token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void malformedCookieIsIgnoredAndReturns401AndWritesXsrfCookie() throws Exception {
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("accessToken", "not.a.jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void customUserDetailsServiceLoadsOrThrows() {
        UserRepository repo = mock(UserRepository.class);
        CustomUserDetailsService svc = new CustomUserDetailsService(repo);

        User user = new User();
        user.setId("u1");
        user.setEmail("asha@approvalflow.test");
        user.setRole(Role.USER);
        when(repo.findByEmailIgnoreCase("asha@approvalflow.test")).thenReturn(Optional.of(user));
        when(repo.findById("u1")).thenReturn(Optional.of(user));
        when(repo.findByEmailIgnoreCase("missing@approvalflow.test")).thenReturn(Optional.empty());

        assertEquals("asha@approvalflow.test", svc.loadUserByUsername("asha@approvalflow.test").getUsername());
        assertEquals("u1", svc.loadById("u1").getId());
        assertThrows(UsernameNotFoundException.class, () -> svc.loadUserByUsername("missing@approvalflow.test"));
    }
}
