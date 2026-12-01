package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.dto.ClientDto;
import com.proyectoUltimo.Proyecto.dto.UserResponseDto;
import com.proyectoUltimo.Proyecto.exception.DuplicateResourceException;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import com.proyectoUltimo.Proyecto.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClientApiController.class)
@Import(ApiExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
class ClientApiSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserPdfReportService userPdfReportService;

    @Test
    void listUsersNeverExposesPasswordHashes() throws Exception {
        UserResponseDto user = new UserResponseDto(1, "cliente@test.com", "Cliente Uno", "USER");
        when(userService.listAllUsers()).thenReturn(List.of(user));

        mockMvc.perform(get("/api/admin_user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("cliente@test.com"))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(content().string(not(containsString("$2a$10$"))));
    }

    @Test
    void getUserByIdReturns200Or404AndNeverExposesPasswordHash() throws Exception {
        UserResponseDto user = new UserResponseDto(5, "cliente@test.com", "Cliente Uno", "USER");
        when(userService.getUserById(5)).thenReturn(user);
        when(userService.getUserById(999)).thenThrow(new ResourceNotFoundException("Usuario no encontrado."));

        mockMvc.perform(get("/api/admin_user/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(get("/api/admin_user/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Usuario no encontrado."));
    }

    @Test
    void createUserRejectsArbitraryRoleAndReturns201WithoutPasswordLeak() throws Exception {
        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nuevo@test.com","fullname":"Nuevo","role":"SUPERADMIN","password":"Password123!"}
                                """))
                .andExpect(status().isBadRequest());

        when(userService.createAdminUser(any(ClientDto.class)))
                .thenReturn(new UserResponseDto(10, "nuevo@test.com", "Nuevo Usuario", "USER"));

        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"Nuevo@Test.com","fullname":"Nuevo Usuario","role":"USER","password":"Password123!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.email").value("nuevo@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(content().string(not(containsString("Password123!"))));

        verify(userService).createAdminUser(any(ClientDto.class));
    }

    @Test
    void createUserReturns409OnDuplicateEmail() throws Exception {
        when(userService.createAdminUser(any(ClientDto.class)))
                .thenThrow(new DuplicateResourceException("El correo ya está registrado"));

        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"Duplicado@Test.com","fullname":"Otro","role":"USER","password":"Password123!"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El correo ya está registrado"));
    }

    @Test
    void deleteUserReturns409OnConflict404OnNotFoundAnd204OnSuccess() throws Exception {
        doThrow(new ResourceInUseException(
                "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas."))
                .when(userService).deleteUser(99);
        doThrow(new ResourceNotFoundException("Usuario no encontrado."))
                .when(userService).deleteUser(404);

        mockMvc.perform(delete("/api/admin_user/99"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value(
                        "No se puede eliminar el usuario porque tiene pedidos o direcciones asociadas."));

        mockMvc.perform(delete("/api/admin_user/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Usuario no encontrado."));

        mockMvc.perform(delete("/api/admin_user/12"))
                .andExpect(status().isNoContent());

        verify(userService).deleteUser(12);
    }

    @Test
    void reportEndpointReturnsPdfBytesWithPdfHeaders() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\n%test\n".getBytes(StandardCharsets.US_ASCII);
        when(userPdfReportService.generateUsersPdf()).thenReturn(pdfBytes);

        mockMvc.perform(get("/api/admin_user/reporte"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("users.pdf")))
                .andExpect(content().bytes(pdfBytes));
    }
}
