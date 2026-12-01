package com.proyectoUltimo.Proyecto.dto;

import com.proyectoUltimo.Proyecto.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Admin-managed user creation payload.
 */
public class ClientDto {

    @NotBlank(message = "El email es requerido")
    @Email(message = "Ingrese un correo electrónico válido")
    @Size(max = 150, message = "El correo electrónico no puede superar los 150 caracteres")
    private String email;

    @NotBlank(message = "El nombre completo es requerido")
    @Size(max = 120, message = "El nombre completo no puede superar los 120 caracteres")
    private String fullname;

    @NotNull(message = "El rol debe ser USER o ADMIN")
    private Role role;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    private String password;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFullname() {
        return fullname;
    }

    public void setFullname(String fullname) {
        this.fullname = fullname;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
