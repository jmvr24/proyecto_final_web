package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        ApiExceptionHandlerTest.StubRestController.class,
        ApiExceptionHandlerTest.StubMvcController.class
})
@Import({
        ApiExceptionHandler.class,
        ApiExceptionHandlerTest.StubRestController.class,
        ApiExceptionHandlerTest.StubMvcController.class
})
@AutoConfigureMockMvc(addFilters = false)
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    record SamplePayload(@NotBlank(message = "El nombre es obligatorio") String name) {
    }

    @RestController
    static class StubRestController {

        @GetMapping("/stub-api/not-found")
        String notFound() {
            throw new ResourceNotFoundException("Usuario no encontrado");
        }

        @GetMapping("/stub-api/duplicate")
        String duplicate() {
            throw new DuplicateResourceException("El correo ya está registrado");
        }

        @GetMapping("/stub-api/in-use")
        String inUse() {
            throw new ResourceInUseException("Recurso en uso");
        }

        @GetMapping("/stub-api/fk")
        String fk() {
            throw new DataIntegrityViolationException("fk violation");
        }

        @GetMapping("/stub-api/illegal")
        String illegal() {
            throw new IllegalArgumentException("Parámetro inválido");
        }

        @GetMapping("/stub-api/items/{id}")
        String item(@PathVariable Integer id) {
            return String.valueOf(id);
        }

        @PostMapping("/stub-api/validate")
        String validate(@Valid @RequestBody SamplePayload payload) {
            return payload.name();
        }

        @GetMapping("/stub-api/forbidden")
        String forbidden() {
            throw new AccessDeniedException("Acceso denegado");
        }
    }

    @Controller
    static class StubMvcController {

        @GetMapping("/stub-mvc/illegal")
        String illegalMvc() {
            throw new IllegalArgumentException("MVC exception must not be hijacked as JSON");
        }
    }

    @Test
    void translatesDomainAndValidationErrorsIntoExpectedJsonStatuses() throws Exception {
        mockMvc.perform(get("/stub-api/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Usuario no encontrado"));

        mockMvc.perform(get("/stub-api/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El correo ya está registrado"));

        mockMvc.perform(get("/stub-api/in-use"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Recurso en uso"));

        mockMvc.perform(get("/stub-api/fk"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").isNotEmpty());

        mockMvc.perform(get("/stub-api/illegal"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Parámetro inválido"));

        mockMvc.perform(get("/stub-api/items/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        mockMvc.perform(post("/stub-api/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value("El nombre es obligatorio"));

        mockMvc.perform(post("/stub-api/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformed-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void doesNotSwallowAccessDeniedOrInterceptMvcControllers() {
        assertThrows(Exception.class, () -> mockMvc.perform(get("/stub-api/forbidden")));
        assertThrows(Exception.class, () -> mockMvc.perform(get("/stub-mvc/illegal")));
    }
}
