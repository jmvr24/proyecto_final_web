package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.RegisterRequestDto;
import com.proyectoUltimo.Proyecto.service.CustomUserDetail;
import com.proyectoUltimo.Proyecto.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Controller handling user registration, login, and role-specific dashboard views.
 */
@Controller
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Renders the public user registration form.
     */
    @GetMapping("/registration")
    public String getRegistrationPage(@ModelAttribute("user") RegisterRequestDto registerRequestDto) {
        return "register";
    }

    /**
     * Persists a newly registered user account and redirects to login on success.
     *
     * @param registerRequestDto validated registration payload
     * @param result             Bean Validation binding result
     * @return registration view on error, or PRG redirect to {@code /login?registered}
     */
    @PostMapping("/registration")
    public String saveUsers(
            @Valid @ModelAttribute("user") RegisterRequestDto registerRequestDto,
            BindingResult result) {
        if (result.hasErrors()) {
            return "register";
        }

        try {
            userService.save(registerRequestDto);
        } catch (IllegalArgumentException ex) {
            result.rejectValue("email", "duplicate", ex.getMessage());
            return "register";
        }

        return "redirect:/login?registered";
    }

    /**
     * Renders the login page.
     */
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /**
     * Renders the profile page for authenticated {@code USER} accounts without extra DB queries
     * when the security principal is already a {@link CustomUserDetail}.
     */
    @GetMapping("/user")
    @PreAuthorize("hasAuthority('USER')")
    public String userPage(Model model, Authentication authentication) {
        model.addAttribute("user", resolveAuthenticatedProfile(authentication));
        return "user";
    }

    /**
     * Renders the dashboard for authenticated {@code ADMIN} accounts without extra DB queries
     * when the security principal is already a {@link CustomUserDetail}.
     */
    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ADMIN')")
    public String adminPage(Model model, Authentication authentication) {
        model.addAttribute("user", resolveAuthenticatedProfile(authentication));
        return "admin";
    }

    private Object resolveAuthenticatedProfile(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetail customUser) {
            return customUser;
        }
        return userService.findRequiredByEmail(authentication != null ? authentication.getName() : null);
    }
}
