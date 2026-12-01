package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * User registration service enforcing standard USER role assignment and normalized emails.
 */
@Service
public class UserServiceImpl implements UserService {

    private static final Role DEFAULT_USER_ROLE = Role.USER;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Override
    public User save(RegisterRequestDto registerDto) {
        String normalizedEmail = registerDto.getEmail().trim().toLowerCase(Locale.ROOT);
        User existingUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existingUser != null) {
            throw new IllegalArgumentException("El correo electrónico ya está registrado");
        }

        User user = new User(
                normalizedEmail,
                passwordEncoder.encode(registerDto.getPassword()),
                DEFAULT_USER_ROLE,
                registerDto.getFullname().trim()
        );

        return userRepository.save(user);
    }
}
