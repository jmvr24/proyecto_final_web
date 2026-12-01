package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
class UserRegistrationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserService userService;

    private static CustomUserDetail samplePrincipal() {
        return new CustomUserDetail(new User("tester@example.com", "hash", Role.USER, "Tester"));
    }

    @Test
    void registrationRejectsShortPasswordAndInvalidEmail() throws Exception {
        mockMvc.perform(post("/registration")
                        .with(user(samplePrincipal()))
                        .with(csrf())
                        .param("fullname", "   ")
                        .param("email", "not-an-email")
                        .param("password", "123")
                        .param("role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("user", "fullname", "email", "password"));

        verifyNoInteractions(userService);
    }

    @Test
    void registrationReturnsRegisterViewOnDuplicateEmailInsteadOf500() throws Exception {
        when(userService.save(any(RegisterRequestDto.class)))
                .thenThrow(new IllegalArgumentException("El correo electrónico ya está registrado"));

        mockMvc.perform(post("/registration")
                        .with(user(samplePrincipal()))
                        .with(csrf())
                        .param("fullname", "Maria Perez")
                        .param("email", "admin99@gmail.com")
                        .param("password", "ValidPass123")
                        .param("role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("user", "email"));
    }

    @Test
    void registrationSucceedsAndIgnoresArbitraryRoleParameter() throws Exception {
        when(userService.save(any(RegisterRequestDto.class)))
                .thenReturn(new User("maria@example.com", "hash", Role.USER, "Maria Perez"));

        mockMvc.perform(post("/registration")
                        .with(user(samplePrincipal()))
                        .with(csrf())
                        .param("fullname", "Maria Perez")
                        .param("email", "maria@example.com")
                        .param("password", "ValidPass123")
                        .param("role", "ADMIN"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        verify(userService).save(any(RegisterRequestDto.class));
    }
}
