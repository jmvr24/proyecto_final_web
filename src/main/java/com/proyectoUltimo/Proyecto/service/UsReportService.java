package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service providing administrative user query and persistence helpers.
 */
@Service
public class UsReportService {

    private final UserRepository userRepository;

    public UsReportService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Lists all users ordered by descending ID.
     *
     * @return list of users
     */
    public List<User> listarUsuarios() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    /**
     * Persists a user entity.
     *
     * @param user user to persist
     * @return saved user
     */
    public User guardarUsuario(User user) {
        return userRepository.save(user);
    }

    /**
     * Finds a user by ID.
     *
     * @param id user ID
     * @return found user or {@code null}
     */
    public User obtenerUsuario(Integer id) {
        return userRepository.findById(id).orElse(null);
    }

    /**
     * Deletes a user by ID.
     *
     * @param id user ID
     */
    public void eliminarUsuario(Integer id) {
        userRepository.deleteById(id);
    }

    /**
     * Finds a user by email case-insensitively after trimming surrounding whitespace.
     *
     * @param email email address to look up
     * @return matching user or {@code null}
     */
    public User buscarPorEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email == null ? "" : email.trim());
    }
}
