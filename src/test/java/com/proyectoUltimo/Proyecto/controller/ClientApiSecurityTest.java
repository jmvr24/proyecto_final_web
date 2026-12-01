package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ClientApiContrller.class)
@AutoConfigureMockMvc(addFilters = false)
class ClientApiSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserPdfReportService userPdfReportService;

    @Test
    void listUsersNeverExposesPasswordHashes() throws Exception {
        User user = new User("cliente@test.com", "$2a$10$secretBcryptHashValue", Role.USER, "Cliente Uno");
        user.setId(1);
        when(userRepository.findAll(any(Sort.class))).thenReturn(List.of(user));

        mockMvc.perform(get("/api/admin_user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("cliente@test.com"))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(content().string(not(containsString("$2a$10$secretBcryptHashValue"))));
    }

    @Test
    void getUserByIdNeverExposesPasswordHash() throws Exception {
        User user = new User("cliente@test.com", "$2a$10$secretBcryptHashValue", Role.USER, "Cliente Uno");
        user.setId(5);
        when(userRepository.findById(5)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/admin_user/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void createUserRejectsArbitraryRoleAndEncodesPasswordWithoutLeakingIt() throws Exception {
        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nuevo@test.com","fullname":"Nuevo","role":"SUPERADMIN","password":"Password123!"}
                                """))
                .andExpect(status().isBadRequest());

        when(userRepository.findByEmailIgnoreCase("nuevo@test.com")).thenReturn(null);
        when(passwordEncoder.encode("Password123!")).thenReturn("$2a$10$encodedAdminCreatedHash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10);
            return u;
        });

        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"Nuevo@Test.com","fullname":"Nuevo Usuario","role":"USER","password":"Password123!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("nuevo@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(content().string(not(containsString("Password123!"))))
                .andExpect(content().string(not(containsString("$2a$10$encodedAdminCreatedHash"))));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("$2a$10$encodedAdminCreatedHash", captor.getValue().getPassword());
        assertNotEquals("Password123!", captor.getValue().getPassword());
    }

    @Test
    void createUserReturns409OnDuplicateEmail() throws Exception {
        when(userRepository.findByEmailIgnoreCase("duplicado@test.com"))
                .thenReturn(new User("duplicado@test.com", "hash", Role.USER, "Existente"));

        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"Duplicado@Test.com","fullname":"Otro","role":"USER","password":"Password123!"}
                                """))
                .andExpect(status().isConflict());

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void deleteUserReturns409OnDataIntegrityViolationAnd204OnSuccess() throws Exception {
        doThrow(new DataIntegrityViolationException("FK constraint"))
                .when(userRepository).deleteById(99);

        mockMvc.perform(delete("/api/admin_user/99"))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/admin_user/12"))
                .andExpect(status().isNoContent());

        verify(userRepository).deleteById(12);
        verify(userRepository).flush();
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

