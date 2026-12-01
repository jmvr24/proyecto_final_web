package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.model.User;

import java.util.List;

/**
 * Contract for user registration, administrative user management, and email lookups.
 */
public interface UserService {

    /**
     * Registers a new standard user account with role {@code USER}.
     *
     * @param registerDto validated registration payload
     * @return persisted {@link User}
     * @throws IllegalArgumentException if the normalized email is already registered
     */
    User save(RegisterRequestDto registerDto);

    /**
     * Lists all users as public-safe projections ordered by descending ID.
     */
    List<UserResponseDto> listAllUsers();

    /**
     * Loads a user projection by ID or throws {@link com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException}.
     */
    UserResponseDto getUserById(Integer id);

    /**
     * Creates an admin-managed user account with normalized email and BCrypt-encoded password.
     *
     * @throws com.proyectoUltimo.Proyecto.exception.DuplicateResourceException if the email already exists
     */
    UserResponseDto createAdminUser(ClientDto clientDto);

    /**
     * Deletes a user by ID after verifying existence and flushing referential constraints.
     */
    void deleteUser(Integer id);

    /**
     * Finds a user by email (case-insensitive with exact-match fallback), returning {@code null} when absent.
     */
    User findByEmail(String email);

    /**
     * Finds a user by email or throws {@link com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException}.
     */
    User findRequiredByEmail(String email);
}
