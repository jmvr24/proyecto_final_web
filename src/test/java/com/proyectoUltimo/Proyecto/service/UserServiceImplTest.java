package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.configuration.AdminBootstrapInitializer;
import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
    void listAllUsersAndGetUserByIdReturnProjectionsWithoutPasswords() {
        User user = new User("cliente@test.com", "$2a$10$secret", Role.USER, "Cliente Uno");
        user.setId(5);
        when(userRepository.findAll(Sort.by(Sort.Direction.DESC, "id"))).thenReturn(List.of(user));
        when(userRepository.findById(5)).thenReturn(Optional.of(user));
        when(userRepository.findById(999)).thenReturn(Optional.empty());

        List<UserResponseDto> list = userService.listAllUsers();
        assertThat(list).containsExactly(new UserResponseDto(5, "cliente@test.com", "Cliente Uno", "USER"));

        UserResponseDto single = userService.getUserById(5);
        assertThat(single).isEqualTo(new UserResponseDto(5, "cliente@test.com", "Cliente Uno", "USER"));

        assertThatThrownBy(() -> userService.getUserById(999))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Usuario no encontrado.");
    }

    @Test
    void createAdminUserNormalizesEmailEncodesPasswordAndHandlesDuplicates() {
        ClientDto dto = new ClientDto();
        dto.setEmail("  Admin.New@Test.com ");
        dto.setFullname("  Nuevo Admin  ");
        dto.setRole(Role.ADMIN);
        dto.setPassword("Password123!");

        when(userRepository.findByEmailIgnoreCase("admin.new@test.com")).thenReturn(null);
        when(passwordEncoder.encode("Password123!")).thenReturn("$2a$10$encodedAdmin");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(15);
            return u;
        });

        UserResponseDto created = userService.createAdminUser(dto);

        assertThat(created).isEqualTo(new UserResponseDto(15, "admin.new@test.com", "Nuevo Admin", "ADMIN"));
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPassword()).isEqualTo("$2a$10$encodedAdmin");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);

        when(userRepository.findByEmailIgnoreCase("admin.new@test.com"))
                .thenReturn(new User("admin.new@test.com", "hash", Role.ADMIN, "Existing"));
        assertThatThrownBy(() -> userService.createAdminUser(dto))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("El correo ya está registrado");

        ClientDto raceDto = new ClientDto();
        raceDto.setEmail("race@test.com");
        raceDto.setFullname("Race User");
        raceDto.setRole(Role.USER);
        raceDto.setPassword("Password123!");
        when(userRepository.findByEmailIgnoreCase("race@test.com")).thenReturn(null);
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("unique_email"));

        assertThatThrownBy(() -> userService.createAdminUser(raceDto))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("El correo ya está registrado");
    }

    @Test
    void deleteUserChecksExistenceFlushesAndTranslatesIntegrityViolation() {
        when(userRepository.existsById(404)).thenReturn(false);
        assertThatThrownBy(() -> userService.deleteUser(404))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Usuario no encontrado.");
        verify(userRepository, never()).deleteById(404);

        when(userRepository.existsById(12)).thenReturn(true);
        userService.deleteUser(12);
        InOrder inOrder = inOrder(userRepository);
        inOrder.verify(userRepository).existsById(12);
        inOrder.verify(userRepository).deleteById(12);
        inOrder.verify(userRepository).flush();

        when(userRepository.existsById(99)).thenReturn(true);
        doThrow(new DataIntegrityViolationException("FK constraint")).when(userRepository).flush();
        assertThatThrownBy(() -> userService.deleteUser(99))
                .isInstanceOf(ResourceInUseException.class)
                .hasMessage("No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas.");
    }

    @Test
    void findByEmailFallsBackToExactMatchAndFindRequiredThrowsWhenAbsent() {
        User fallbackUser = new User("legacy@test.com", "hash", Role.USER, "Legacy");
        when(userRepository.findByEmailIgnoreCase("legacy@test.com")).thenReturn(null);
        when(userRepository.findByEmail("legacy@test.com")).thenReturn(fallbackUser);

        assertThat(userService.findByEmail("  legacy@test.com  ")).isSameAs(fallbackUser);
        assertThat(userService.findByEmail("   ")).isNull();

        when(userRepository.findByEmailIgnoreCase("missing@test.com")).thenReturn(null);
        when(userRepository.findByEmail("missing@test.com")).thenReturn(null);
        assertThatThrownBy(() -> userService.findRequiredByEmail("missing@test.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Usuario no encontrado.");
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
