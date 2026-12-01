package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Serializable Spring Security {@link UserDetails} principal decoupled from JPA entities.
 */
public class CustomUserDetail implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Integer id;
    private final String email;
    private final String fullname;
    private final String password;
    private final List<GrantedAuthority> authorities;

    public CustomUserDetail(User user) {
        Objects.requireNonNull(user, "user must not be null");
        this.id = user.getId();
        this.email = user.getEmail();
        this.fullname = user.getFullname();
        this.password = user.getPassword();
        Role role = user.getRole();
        this.authorities = role == null
                ? List.of()
                : List.of(new SimpleGrantedAuthority(role.name()));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    public Integer getId() {
        return id;
    }

    public String getFullname() {
        return fullname;
    }

    public String getEmail() {
        return email;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }
}
