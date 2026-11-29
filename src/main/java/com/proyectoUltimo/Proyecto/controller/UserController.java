package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/**
 * Controlador encargado de manejar las peticiones relacionadas con los usuarios,
 * como el registro, login y acceso a las páginas del usuario y del administrador.
 */
@Controller
public class UserController {

    // Inyección de dependencia del servicio que proporciona detalles del usuario
    @Autowired
    private UserDetailsService userDetailsService;

    // Inyección de dependencia del servicio personalizado de usuarios
    @Autowired
    private UserService userService;

    /**
     * Muestra la página de registro.
     *
     * @param userDto Objeto que representa los datos del usuario que se está registrando.
     * @return Nombre de la vista HTML del formulario de registro.
     */
    @GetMapping("/registration")
    public String getRegistrationPage(@ModelAttribute("user") RegisterRequestDto registerRequestDto) {
        return "register";
    }

    /**
     * Guarda los datos del usuario enviado desde el formulario de registro.
     *
     * @param registerRequestDto Objeto con los datos ingresados por el usuario.
     * @param result Resultado de validación Bean Validation.
     * @param model Objeto para enviar mensajes a la vista.
     * @return La vista del formulario de registro si hay errores, o inicio tras éxito.
     */
    @PostMapping("/registration")
    public String saveUsers(
            @Valid @ModelAttribute("user") RegisterRequestDto registerRequestDto,
            BindingResult result,
            Model model) {
        if (result.hasErrors()) {
            return "register";
        }

        try {
            userService.save(registerRequestDto);
        } catch (IllegalArgumentException ex) {
            result.rejectValue("email", "duplicate", ex.getMessage());
            return "register";
        }

        model.addAttribute("message", "¡Registro exitoso, ahora puedes iniciar sesión y hacer tu pedido!");
        return "index";
    }

    /**
     * Muestra la página de inicio de sesión (login).
     *
     * @return Nombre de la vista del login.
     */
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /**
     * Muestra la página para usuarios autenticados con rol USER.
     *
     * @param model Objeto para pasar datos a la vista.
     * @param principal Objeto que contiene información del usuario autenticado.
     * @return Vista "user.html" con los datos del usuario.
     */
    @GetMapping("/user")
    @PreAuthorize("hasAuthority('USER')")
    public String userPage(Model model, Principal principal) {
        // Obtiene el nombre del usuario autenticado desde el principal
        UserDetails userDetails = userDetailsService.loadUserByUsername(principal.getName());

        // Agrega el objeto user al modelo para mostrarlo en la vista
        model.addAttribute("user", userDetails);

        // Devuelve la vista user.html
        return "user";
    }

    /**
     * Muestra la página para usuarios con rol ADMIN.
     *
     * @param model Objeto para pasar datos a la vista.
     * @param principal Objeto con información del usuario autenticado.
     * @return Vista "admin.html" con los datos del usuario.
     */
    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN')")
    public String adminPage(Model model, Principal principal) {
        // Obtiene los detalles del usuario usando su nombre de usuario
        UserDetails userDetails = userDetailsService.loadUserByUsername(principal.getName());

        // Agrega el usuario autenticado al modelo
        model.addAttribute("user", userDetails);

        // Devuelve la vista admin.html
        return "admin";
    }
}