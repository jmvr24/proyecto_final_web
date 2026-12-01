package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(UserController.class)
class UserRegistrationSecurityTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void userAndAdminPagesReuseCustomUserDetailPrincipalWithoutQueryingUserService() throws Exception {
        CustomUserDetail regularPrincipal = samplePrincipal();
        CustomUserDetail adminPrincipal = new CustomUserDetail(
                new User("admin@example.com", "hash", Role.ADMIN, "Admin Principal"));

        mockMvc.perform(get("/user").with(user(regularPrincipal)))
                .andExpect(status().isOk())
                .andExpect(view().name("user"))
                .andExpect(model().attribute("user", regularPrincipal));

        mockMvc.perform(get("/admin").with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(view().name("admin"))
                .andExpect(model().attribute("user", adminPrincipal));

        verifyNoInteractions(userService);
    }

    @Test
    void userPageFallsBackToUserServiceWhenPrincipalIsNotCustomUserDetail() throws Exception {
        User domainUser = new User("fallback@example.com", "hash", Role.USER, "Fallback User");
        when(userService.findRequiredByEmail("fallback@example.com")).thenReturn(domainUser);

        org.springframework.security.core.userdetails.User genericPrincipal =
                new org.springframework.security.core.userdetails.User(
                        "fallback@example.com", "hash", List.of(new SimpleGrantedAuthority("USER")));

        mockMvc.perform(get("/user").with(user(genericPrincipal)))
                .andExpect(status().isOk())
                .andExpect(view().name("user"))
                .andExpect(model().attribute("user", domainUser));

        verify(userService).findRequiredByEmail("fallback@example.com");
    }
}
