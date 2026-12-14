package com.example.approval.service;

import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.user.UpdateUserRequestDto;
import com.example.approval.dto.user.UpdateUserStatusDto;
import com.example.approval.dto.user.UserResponseDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.ResourceNotFoundException;
import com.example.approval.model.User;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository users;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(users);
    }

    @Test
    void listSortsAlphabeticallyAndPaginates() {
        User u1 = makeUser("1", "Ravi", "ravi@approvalflow.test", Role.REVIEWER, true);
        User u2 = makeUser("2", "Asha", "asha@approvalflow.test", Role.USER, true);
        when(users.findAll()).thenReturn(List.of(u1, u2));

        PageResponseDto<UserResponseDto> page = userService.list(0, 1);
        assertEquals(1, page.content().size());
        assertEquals("Asha", page.content().get(0).name());
        assertEquals(2, page.totalElements());
        assertEquals(2, page.totalPages());
        assertFalse(page.last());
    }

    @Test
    void updateValidatesDuplicateEmailAndSaves() {
        User asha = makeUser("1", "Asha", "asha@approvalflow.test", Role.USER, true);
        User other = makeUser("2", "Karthik", "karthik@approvalflow.test", Role.USER, true);

        when(users.findById("1")).thenReturn(Optional.of(asha));
        when(users.findByEmailIgnoreCase("karthik@approvalflow.test")).thenReturn(Optional.of(other));
        assertThrows(BadRequestException.class,
                () -> userService.update("1", new UpdateUserRequestDto("Asha", "karthik@approvalflow.test")));

        when(users.findByEmailIgnoreCase("asha.new@approvalflow.test")).thenReturn(Optional.empty());
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        UserResponseDto updated = userService.update("1", new UpdateUserRequestDto("Asha N", "asha.new@approvalflow.test"));
        assertEquals("Asha N", updated.name());
        assertEquals("asha.new@approvalflow.test", updated.email());
    }

    @Test
    void activeTogglesStatusAndGetThrowsOnMissing() {
        User asha = makeUser("1", "Asha", "asha@approvalflow.test", Role.USER, true);
        when(users.findById("1")).thenReturn(Optional.of(asha));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponseDto deactivated = userService.active("1", new UpdateUserStatusDto(false));
        assertFalse(deactivated.active());
        UserResponseDto reactivated = userService.active("1", new UpdateUserStatusDto(true));
        assertTrue(reactivated.active());

        when(users.findById("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> userService.get("missing"));
    }

    private static User makeUser(String id, String name, String email, Role role, boolean active) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(active);
        return u;
    }
}
