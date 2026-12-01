package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.configuration.AdminBootstrapInitializer;
import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void publicRegistrationWithAdminPatternEmailAlwaysAssignsUserRoleAndNormalizesEmail() {
        RegisterRequestDto dto = new RegisterRequestDto("  AdminHacker@GMAIL.COM ", "StrongPass123", "  Ada Lovelace  ");
        when(userRepository.findByEmailIgnoreCase("adminhacker@gmail.com")).thenReturn(null);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = userService.save(dto);

        assertThat(saved.getEmail()).isEqualTo("adminhacker@gmail.com");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getFullname()).isEqualTo("Ada Lovelace");
        assertThat(saved.getPassword()).isEqualTo("hashed-pw");
    }

    @Test
    void publicRegistrationRejectsDuplicateEmailCaseInsensitively() {
        RegisterRequestDto dto = new RegisterRequestDto("User@Example.com", "StrongPass123", "User One");
        when(userRepository.findByEmailIgnoreCase("user@example.com"))
                .thenReturn(new User("user@example.com", "hash", Role.USER, "User One"));

        assertThatThrownBy(() -> userService.save(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("registrado");

        verify(userRepository, never()).save(any());
    }

    @Test
    void adminBootstrapCreatesAdminOnlyWhenConfiguredAndNotExisting() {
        when(userRepository.findByEmailIgnoreCase("owner@restaurante.test")).thenReturn(null);
        when(passwordEncoder.encode("SuperSecret#2026")).thenReturn("encoded-admin");

        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
                userRepository,
                passwordEncoder,
                "Owner@Restaurante.test",
                "SuperSecret#2026",
                "Owner Admin"
        );

        initializer.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("owner@restaurante.test");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(captor.getValue().getPassword()).isEqualTo("encoded-admin");
    }

    @Test
    void adminBootstrapSkipsWhenNotConfigured() {
        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
                userRepository,
                passwordEncoder,
                "",
                "",
                ""
        );

        initializer.run(new DefaultApplicationArguments());

        verifyNoInteractions(userRepository, passwordEncoder);
    }
}
