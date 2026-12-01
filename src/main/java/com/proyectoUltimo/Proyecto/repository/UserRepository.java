package com.proyectoUltimo.Proyecto.repository;

import com.proyectoUltimo.Proyecto.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for {@link User} entities.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    /**
     * Exact-match lookup by email address.
     */
    User findByEmail(String email);

    /**
     * Case-insensitive lookup by email address.
     */
    User findByEmailIgnoreCase(String email);
}
