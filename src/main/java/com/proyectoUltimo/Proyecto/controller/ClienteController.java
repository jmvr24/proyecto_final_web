package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;

/**
 * Administrative MVC controller for listing, creating, viewing, deleting,
 * and exporting registered users.
 */
@Controller
@PreAuthorize("hasAuthority('ADMIN')")
public class ClienteController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserPdfReportService userPdfReportService;

    /**
     * Renders the administrative users table ordered by descending ID.
     *
     * @param model view model
     * @return view name {@code "admin_user"}
     */
    @GetMapping("/admin_user")
    public String pageCliente(Model model) {
        var users = userRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        model.addAttribute("users", users);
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
        ClientDto clientDto = new ClientDto();
        model.addAttribute("clientDto", clientDto);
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
        String normalizedEmail = clientDto.getEmail() == null
                ? ""
                : clientDto.getEmail().trim().toLowerCase(Locale.ROOT);

        if (!normalizedEmail.isEmpty() && userRepository.findByEmailIgnoreCase(normalizedEmail) != null) {
            result.addError(new FieldError("clientDto", "email", clientDto.getEmail(), false, null, null,
                    "El correo ya está registrado"));
        }

        if (result.hasErrors()) {
            return "create";
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(clientDto.getPassword()));
        user.setFullname(clientDto.getFullname().trim());
        user.setRole(clientDto.getRole());

        userRepository.save(user);

        return "redirect:/admin_user";
    }

    /**
     * Deletes a user by ID, handling referential integrity violations gracefully.
     *
     * @param id                 user ID
     * @param redirectAttributes flash attributes for user feedback
     * @return redirect to {@code /admin_user}
     */
    @PostMapping("/admin_user/eliminar/{id}")
    public String eliminarUsuario(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            userRepository.deleteById(id);
            userRepository.flush();
            redirectAttributes.addFlashAttribute("success", "Usuario eliminado correctamente.");
        } catch (DataIntegrityViolationException ex) {
            redirectAttributes.addFlashAttribute("error",
                    "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas.");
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
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("ID inválido: " + id));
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
