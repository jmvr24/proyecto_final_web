package com.proyectoUltimo.Proyecto.dto;

import com.proyectoUltimo.Proyecto.model.User;

/**
 * Public-safe user projection that never exposes password hashes.
 */
public record UserResponseDto(
        Integer id,
        String email,
        String fullname,
        String role
) {
    public static UserResponseDto from(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getEmail(),
                user.getFullname(),
                user.getRole() != null ? user.getRole().name() : null
        );
    }
}
