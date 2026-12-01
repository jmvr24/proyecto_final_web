package com.proyectoUltimo.Proyecto.repository;

import com.proyectoUltimo.Proyecto.model.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for {@link Address} entities.
 */
@Repository
public interface AddressRepository extends JpaRepository<Address, Integer> {
}
