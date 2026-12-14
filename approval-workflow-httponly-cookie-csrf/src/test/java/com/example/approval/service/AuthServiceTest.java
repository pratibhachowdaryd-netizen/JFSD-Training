package com.example.approval.service;

import com.example.approval.dto.auth.LoginRequestDto;
import com.example.approval.dto.auth.RegisterRequestDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.UserRepository;
import com.example.approval.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;

    @Mock
    private AuthenticationManager authenticationManager;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(users, passwordEncoder, authenticationManager);
    }

    @Test
    void registerHashesPasswordAndForcesUserRole() {
        RegisterRequestDto dto = new RegisterRequestDto("  Neha Verma  ", "NEHA@ApprovalFlow.test ", "Password@123");
        when(users.existsByEmailIgnoreCase(dto.email())).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("6744b0a1f1a2b3c4d5e6f099");
            return u;
        });

        User saved = authService.register(dto);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        User persisted = captor.getValue();
        assertEquals("Neha Verma", persisted.getName());
        assertEquals("neha@approvalflow.test", persisted.getEmail());
        assertEquals(Role.USER, persisted.getRole());
        assertTrue(persisted.getActive());
        assertNotEquals("Password@123", persisted.getPasswordHash());
        assertTrue(passwordEncoder.matches("Password@123", persisted.getPasswordHash()));
        assertEquals("6744b0a1f1a2b3c4d5e6f099", saved.getId());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequestDto dto = new RegisterRequestDto("Asha", "asha@approvalflow.test", "Password@123");
        when(users.existsByEmailIgnoreCase(dto.email())).thenReturn(true);

        assertThrows(BadRequestException.class, () -> authService.register(dto));
    }

    @Test
    void loginUpdatesLastLoginAt() {
        User user = new User();
        user.setId("6744b0a1f1a2b3c4d5e6f004");
        user.setEmail("asha@approvalflow.test");
        user.setRole(Role.USER);
        user.setActive(true);
        UserPrincipal principal = new UserPrincipal(user);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserPrincipal result = authService.login(new LoginRequestDto("asha@approvalflow.test", "Password@123"));

        assertEquals("6744b0a1f1a2b3c4d5e6f004", result.getId());
        assertNotNull(user.getLastLoginAt());
        verify(users).save(user);
    }

    @Test
    void loginPropagatesInvalidCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));
        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequestDto("asha@approvalflow.test", "wrong")));
    }

    @Test
    void loginPropagatesInactiveAccount() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new DisabledException("Disabled"));
        assertThrows(DisabledException.class,
                () -> authService.login(new LoginRequestDto("suresh@approvalflow.test", "Password@123")));
    }
}
