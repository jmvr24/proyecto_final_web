package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.model.User;

/**
 * Contract for user registration operations.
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
}
