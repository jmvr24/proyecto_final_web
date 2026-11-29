package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Administrative REST controller for user management and PDF user report exports.
 */
@RestController
@RequestMapping("/api/admin_user")
@PreAuthorize("hasAuthority('ADMIN')")
@Tag(name = "Administración de Usuarios", description = "API para crear, listar, eliminar, ver y reportar usuarios")
public class ClientApiContrller {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserPdfReportService userPdfReportService;

    /**
     * Lists all users ordered by descending ID without exposing password hashes.
     *
     * @return list of user projections
     */
    @Operation(summary = "Listar usuarios",
            description = "Devuelve la lista completa de usuarios ordenados por ID descendente")
    @ApiResponse(responseCode = "200", description = "Lista obtenida correctamente",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = UserResponseDto.class)))
    @GetMapping
    public List<UserResponseDto> listarUsuarios() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(UserResponseDto::from)
                .toList();
    }

    /**
     * Returns a single user projection by ID.
     *
     * @param id user ID
     * @return user projection
     */
    @Operation(summary = "Ver perfil de usuario",
            description = "Obtiene los datos de un usuario específico por su ID")
    @ApiResponse(responseCode = "200", description = "Usuario encontrado",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = UserResponseDto.class)))
    @ApiResponse(responseCode = "400", description = "ID inválido")
    @GetMapping("/{id}")
    public UserResponseDto verPerfilUsuario(@PathVariable Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("ID inválido: " + id));
        return UserResponseDto.from(user);
    }

    /**
     * Creates a new user account with a normalized email and BCrypt-encoded password.
     *
     * @param clientDto validated user payload
     * @return {@code 201 Created} with {@link UserResponseDto}, or {@code 409 Conflict} on duplicate email
     */
    @Operation(summary = "Crear nuevo usuario",
            description = "Crea un usuario nuevo, validando que el email no esté duplicado")
    @ApiResponse(responseCode = "201", description = "Usuario creado correctamente",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = UserResponseDto.class)))
    @ApiResponse(responseCode = "400", description = "Datos inválidos",
            content = @Content)
    @ApiResponse(responseCode = "409", description = "El correo ya está registrado",
            content = @Content)
    @PostMapping
    public ResponseEntity<?> crearUsuario(@Valid @RequestBody ClientDto clientDto) {
        String normalizedEmail = clientDto.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmailIgnoreCase(normalizedEmail) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "El correo ya está registrado"));
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(clientDto.getPassword()));
        user.setFullname(clientDto.getFullname().trim());
        user.setRole(clientDto.getRole());

        try {
            User saved = userRepository.save(user);
            return ResponseEntity.status(HttpStatus.CREATED).body(UserResponseDto.from(saved));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "El correo ya está registrado"));
        }
    }

    /**
     * Deletes a user by ID, returning {@code 409 Conflict} when referenced by orders or addresses.
     *
     * @param id user ID
     * @return {@code 204 No Content} on success or {@code 409 Conflict} on FK constraint violation
     */
    @Operation(summary = "Eliminar usuario",
            description = "Elimina un usuario dado su ID")
    @ApiResponse(responseCode = "204", description = "Usuario eliminado correctamente")
    @ApiResponse(responseCode = "409", description = "El usuario tiene registros asociados")
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminarUsuario(@PathVariable Integer id) {
        try {
            userRepository.deleteById(id);
            userRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error",
                            "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas."));
        }
    }

    /**
     * Generates and returns the registered users PDF report after rendering succeeds.
     *
     * @return PDF document response entity
     */
    @Operation(summary = "Generar reporte PDF de usuarios",
            description = "Genera y descarga un reporte en PDF con la información de todos los usuarios")
    @ApiResponse(responseCode = "200", description = "Reporte PDF generado correctamente",
            content = @Content(mediaType = "application/pdf"))
    @GetMapping("/reporte")
    public ResponseEntity<byte[]> generarReporte() {
        byte[] pdfBytes = userPdfReportService.generateUsersPdf();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users.pdf\"")
                .body(pdfBytes);
    }
}

