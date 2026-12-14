package com.example.approval.controller;

import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.GlobalExceptionHandler;
import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import com.example.approval.security.CustomUserDetailsService;
import com.example.approval.security.JwtAuthenticationFilter;
import com.example.approval.security.JwtService;
import com.example.approval.security.SecurityConfig;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=VGVzdFNlY3JldEtleUZvckxvY2FsRGV2ZWxvcG1lbnRPbmx5MTIzNDU2Nzg5MDEyMzQ1Njc4OTA=",
        "app.jwt.expiration-ms=3600000",
        "app.cookie.secure=false"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void csrfEndpointIssuesXsrfCookie() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }

    @Test
    void registerRequiresCsrfAndValidatesPayload() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neha\",\"email\":\"neha@approvalflow.test\",\"password\":\"Password@123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));

        Cookie xsrf = fetchXsrfCookie();

        User created = activeUser("6744b0a1f1a2b3c4d5e6f099", "Neha", "neha@approvalflow.test", Role.USER);
        when(authService.register(any())).thenReturn(created);

        mockMvc.perform(post("/api/auth/register")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neha\",\"email\":\"neha@approvalflow.test\",\"password\":\"Password@123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        when(authService.register(any())).thenThrow(new BadRequestException("Email is already registered"));
        mockMvc.perform(post("/api/auth/register")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neha\",\"email\":\"neha@approvalflow.test\",\"password\":\"Password@123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void loginSetsHttpOnlyCookieAndLogoutClearsIt() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        User asha = activeUser("6744b0a1f1a2b3c4d5e6f004", "Asha Nair", "asha@approvalflow.test", Role.USER);
        UserPrincipal principal = new UserPrincipal(asha);
        when(authService.login(any())).thenReturn(principal);
        when(userDetailsService.loadById(asha.getId())).thenReturn(principal);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@approvalflow.test\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("accessToken"))
                .andExpect(cookie().httpOnly("accessToken", true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")))
                .andExpect(jsonPath("$.data.user.email").value("asha@approvalflow.test"))
                .andExpect(jsonPath("$.data.token").doesNotExist())
                .andReturn();

        String accessToken = loginResult.getResponse().getCookie("accessToken").getValue();
        assertTrue(jwtService.isValid(accessToken));

        mockMvc.perform(post("/api/auth/logout")
                        .cookie(xsrf, new Cookie("accessToken", accessToken))
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("accessToken", 0))
                .andExpect(jsonPath("$.data").value("Access cookie cleared"));
    }

    @Test
    void loginRejectsInvalidCredentials() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        when(authService.login(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@approvalflow.test\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void loginRejectsInactiveAccount() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        when(authService.login(any())).thenThrow(new DisabledException("Disabled"));
        mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"suresh@approvalflow.test\",\"password\":\"Password@123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User account is inactive"));
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("XSRF-TOKEN");
    }

    private static User activeUser(String id, String name, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private static void assertTrue(boolean cond) {
        org.junit.jupiter.api.Assertions.assertTrue(cond);
    }
}
