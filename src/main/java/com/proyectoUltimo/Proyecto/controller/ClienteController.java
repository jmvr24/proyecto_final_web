package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import com.proyectoUltimo.Proyecto.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Administrative MVC controller for listing, creating, viewing, deleting,
 * and exporting registered users.
 */
@Controller
@PreAuthorize("hasAuthority('ADMIN')")
public class ClienteController {

    private final UserService userService;
    private final UserPdfReportService userPdfReportService;

    public ClienteController(UserService userService, UserPdfReportService userPdfReportService) {
        this.userService = userService;
        this.userPdfReportService = userPdfReportService;
    }

    /**
     * Renders the administrative users table ordered by descending ID.
     *
     * @param model view model
     * @return view name {@code "admin_user"}
     */
    @GetMapping("/admin_user")
    public String pageCliente(Model model) {
        model.addAttribute("users", userService.listAllUsers());
        return "admin_user";
    }

    /**
     * Renders the user creation form.
     *
     * @param model view model
     * @return view name {@code "create"}
     */
    @GetMapping("/create")
    public String createClient(Model model) {
        model.addAttribute("clientDto", new ClientDto());
        return "create";
    }

    /**
     * Validates and creates a new user account with an encoded password.
     *
     * @param clientDto validated form payload
     * @param result    binding and validation result
     * @return redirect to {@code /admin_user} on success, or {@code "create"} on error
     */
    @PostMapping("/create")
    public String createClient(@Valid @ModelAttribute ClientDto clientDto, BindingResult result) {
        if (result.hasErrors()) {
            return "create";
        }

        try {
            userService.createAdminUser(clientDto);
        } catch (DuplicateResourceException ex) {
            result.addError(new FieldError("clientDto", "email", clientDto.getEmail(), false, null, null,
                    ex.getMessage()));
            return "create";
        }

        return "redirect:/admin_user";
    }

    /**
     * Deletes a user by ID, handling missing records and referential integrity violations gracefully.
     *
     * @param id                 user ID
     * @param redirectAttributes flash attributes for user feedback
     * @return redirect to {@code /admin_user}
     */
    @PostMapping("/admin_user/eliminar/{id}")
    public String eliminarUsuario(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            userService.deleteUser(id);
            redirectAttributes.addFlashAttribute("success", "Usuario eliminado correctamente.");
        } catch (ResourceNotFoundException | ResourceInUseException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin_user";
    }

    /**
     * Displays a single user's profile view.
     *
     * @param id    user ID
     * @param model view model
     * @return view name {@code "user"}
     */
    @GetMapping("/admin_user/perfil/{id}")
    public String verPerfilUsuario(@PathVariable Integer id, Model model) {
        UserResponseDto user = userService.getUserById(id);
        model.addAttribute("user", user);
        return "user";
    }

    /**
     * Generates and returns the registered users PDF report after rendering succeeds.
     *
     * @return PDF document response entity
     */
    @GetMapping("/admin_user/reporte")
    public ResponseEntity<byte[]> generarReporte() {
        byte[] pdfBytes = userPdfReportService.generateUsersPdf();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users.pdf\"")
                .body(pdfBytes);
    }
}
