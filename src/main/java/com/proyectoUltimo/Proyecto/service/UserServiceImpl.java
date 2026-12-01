package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * User service enforcing normalized emails, BCrypt password encoding,
 * standard USER role assignment on self-registration, and admin user lifecycle operations.
 */
@Service
public class UserServiceImpl implements UserService {

    private static final Role DEFAULT_USER_ROLE = Role.USER;
    private static final String USER_NOT_FOUND_MESSAGE = "Usuario no encontrado.";
    private static final String ADMIN_DUPLICATE_EMAIL_MESSAGE = "El correo ya está registrado";
    private static final String USER_IN_USE_MESSAGE =
            "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas.";

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;

    public UserServiceImpl(PasswordEncoder passwordEncoder, UserRepository userRepository) {
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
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

    @Override
    @Transactional(readOnly = true)
    public List<UserResponseDto> listAllUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(UserResponseDto::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getUserById(Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(USER_NOT_FOUND_MESSAGE));
        return UserResponseDto.from(user);
    }

    @Override
    @Transactional
    public UserResponseDto createAdminUser(ClientDto clientDto) {
        String normalizedEmail = clientDto.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmailIgnoreCase(normalizedEmail) != null) {
            throw new DuplicateResourceException(ADMIN_DUPLICATE_EMAIL_MESSAGE);
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(clientDto.getPassword()));
        user.setFullname(clientDto.getFullname().trim());
        user.setRole(clientDto.getRole());

        try {
            User saved = userRepository.save(user);
            return UserResponseDto.from(saved != null ? saved : user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(ADMIN_DUPLICATE_EMAIL_MESSAGE);
        }
    }

    @Override
    @Transactional
    public void deleteUser(Integer id) {
        if (id == null || !userRepository.existsById(id)) {
            throw new ResourceNotFoundException(USER_NOT_FOUND_MESSAGE);
        }

        try {
            userRepository.deleteById(id);
            userRepository.flush();
        } catch (EmptyResultDataAccessException ex) {
            throw new ResourceNotFoundException(USER_NOT_FOUND_MESSAGE);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceInUseException(USER_IN_USE_MESSAGE, ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String trimmed = email.trim();
        User user = userRepository.findByEmailIgnoreCase(trimmed);
        if (user == null) {
            user = userRepository.findByEmail(trimmed);
        }
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public User findRequiredByEmail(String email) {
        User user = findByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException(USER_NOT_FOUND_MESSAGE);
        }
        return user;
    }
}
