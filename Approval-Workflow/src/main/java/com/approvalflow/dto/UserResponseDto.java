package com.approvalflow.dto;

import com.approvalflow.enums.Role;

public record UserResponseDto(
    String id,
    String name,
    String email,
    Role role,
    boolean active,
    int activeRequestCount
) {}
