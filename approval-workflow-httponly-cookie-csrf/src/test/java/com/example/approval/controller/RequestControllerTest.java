package com.example.approval.controller;

import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.RequestActorDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.exception.GlobalExceptionHandler;
import com.example.approval.model.User;
import com.example.approval.model.enums.ActorRole;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.security.CustomUserDetailsService;
import com.example.approval.security.JwtAuthenticationFilter;
import com.example.approval.security.JwtService;
import com.example.approval.security.SecurityConfig;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.RequestService;
import com.example.approval.service.UserService;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({UserController.class, RequestController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=VGVzdFNlY3JldEtleUZvckxvY2FsRGV2ZWxvcG1lbnRPbmx5MTIzNDU2Nzg5MDEyMzQ1Njc4OTA=",
        "app.jwt.expiration-ms=3600000",
        "app.cookie.secure=false"
})
class RequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RequestService requestService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    void unauthenticatedRequestsReturn401Json() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void adminOnlyUsersEndpointRejectsRegularUserWith403() throws Exception {
        User asha = makeUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        User admin = makeUser("a1", "Priya Sharma", "admin@approvalflow.test", Role.ADMIN);

        Cookie ashaCookie = authCookieFor(asha);
        Cookie adminCookie = authCookieFor(admin);

        when(userService.get("u1")).thenReturn(asha);
        when(userService.list(0, 20)).thenReturn(new PageResponseDto<>(List.of(), 0, 20, 0, 0, true));

        mockMvc.perform(get("/api/users/me").cookie(ashaCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("asha@approvalflow.test"));

        mockMvc.perform(get("/api/users").cookie(ashaCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        mockMvc.perform(get("/api/users").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createRequestEnforcesCsrfAndValidationAndReturns201() throws Exception {
        User asha = makeUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        Cookie auth = authCookieFor(asha);
        Cookie xsrf = new Cookie("XSRF-TOKEN", "test-xsrf-token");

        mockMvc.perform(post("/api/requests")
                        .cookie(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Laptop\",\"description\":\"Desc\",\"category\":\"IT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));

        mockMvc.perform(post("/api/requests")
                        .cookie(auth, xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"Desc\",\"category\":\"IT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());

        mockMvc.perform(post("/api/requests")
                        .cookie(auth, xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Laptop\",\"description\":\"Desc\",\"category\":\"XX\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest());

        RequestResponseDto resp = new RequestResponseDto(
                "req1", "REQ-2026-ABCDEF12", "Laptop", "Desc",
                RequestCategory.IT, RequestPriority.HIGH, RequestStatus.DRAFT,
                new RequestActorDto("u1", "Asha Nair", ActorRole.USER),
                null, null, null, null, null, null, false, null, false, null,
                List.of(), Instant.now(), Instant.now(), 1L);
        when(requestService.create(any(), any())).thenReturn(resp);

        mockMvc.perform(post("/api/requests")
                        .cookie(auth, xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Laptop\",\"description\":\"Desc\",\"category\":\"IT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.requestNo").value("REQ-2026-ABCDEF12"));

        mockMvc.perform(delete("/api/requests/req1")
                        .cookie(auth, xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("req1"));
    }

    private Cookie authCookieFor(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadById(user.getId())).thenReturn(principal);
        return new Cookie("accessToken", jwtService.generateToken(principal));
    }

    private static User makeUser(String id, String name, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(true);
        return u;
    }
}
