package com.proyectoUltimo.Proyecto.controller;

import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.UsReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ClientApiContrller.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ClientApiSecurityTest.StubDataSourceConfig.class)
class ClientApiSecurityTest {

    @TestConfiguration
    static class StubDataSourceConfig {
        @Bean
        DataSource dataSource() {
            return new AbstractDataSource() {
                @Override
                public Connection getConnection() {
                    throw new UnsupportedOperationException("Not needed for JSON API tests");
                }

                @Override
                public Connection getConnection(String username, String password) {
                    throw new UnsupportedOperationException("Not needed for JSON API tests");
                }
            };
        }

        @Bean
        UsReportService usReportService(UserRepository userRepository) {
            return new UsReportService(userRepository);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void listUsersNeverExposesPasswordHashes() throws Exception {
        User user = new User("cliente@test.com", "$2a$10$secretBcryptHashValue", "USER", "Cliente Uno");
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
        User user = new User("cliente@test.com", "$2a$10$secretBcryptHashValue", "USER", "Cliente Uno");
        user.setId(5);
        when(userRepository.findById(5)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/admin_user/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void createUserRejectsArbitraryRoleAndReturnsCreatedWithoutPassword() throws Exception {
        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nuevo@test.com","fullname":"Nuevo","role":"SUPERADMIN"}
                                """))
                .andExpect(status().isBadRequest());

        when(userRepository.findByEmailIgnoreCase("nuevo@test.com")).thenReturn(null);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10);
            return u;
        });

        mockMvc.perform(post("/api/admin_user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"Nuevo@Test.com","fullname":"Nuevo Usuario","role":"USER"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("nuevo@test.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}
