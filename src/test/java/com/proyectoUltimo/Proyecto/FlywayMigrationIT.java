package com.proyectoUltimo.Proyecto;

import com.proyectoUltimo.Proyecto.model.Order;
import com.proyectoUltimo.Proyecto.model.OrderStatus;
import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.OrderRepository;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import com.proyectoUltimo.Proyecto.service.UserPdfReportService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FlywayMigrationIT {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserPdfReportService userPdfReportService;

    @Test
    void flywayAppliesV1AndV2WithoutPendingMigrations() {
        List<String> appliedVersions = Arrays.stream(flyway.info().applied())
                .map(info -> info.getVersion().getVersion())
                .toList();
        MigrationInfo[] pending = flyway.info().pending();

        assertEquals(List.of("1", "2"), appliedVersions, "Flyway must apply exactly V1 and V2 on a fresh schema");
        assertEquals(0, pending.length, "No Flyway migrations should remain pending");
    }

    @Test
    void duplicateTransactionIdIsRejectedByDatabaseUniqueConstraint() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = userRepository.save(new User(
                "flyway-tx-" + suffix + "@test.local",
                "$2a$10$dummyhashfortesting0000000000000000000000000000000000",
                Role.USER,
                "Flyway Tx User"));

        Order first = null;
        try {
            String duplicateTxId = "dup-tx-" + suffix;

            first = new Order();
            first.setUser(user);
            first.setOrderDate(LocalDateTime.now());
            first.setTotalAmount(new BigDecimal("25000.00"));
            first.setStatus(OrderStatus.SIMULADO_PAGADO);
            first.setPaymentMethod("Simulación Sandbox (Tarjeta)");
            first.setTransactionId(duplicateTxId);
            first = orderRepository.saveAndFlush(first);

            Order duplicate = new Order();
            duplicate.setUser(user);
            duplicate.setOrderDate(LocalDateTime.now());
            duplicate.setTotalAmount(new BigDecimal("30000.00"));
            duplicate.setStatus(OrderStatus.SIMULADO_PAGADO);
            duplicate.setPaymentMethod("Simulación Sandbox (Tarjeta)");
            duplicate.setTransactionId(duplicateTxId);

            assertThrows(DataIntegrityViolationException.class, () -> orderRepository.saveAndFlush(duplicate));
        } finally {
            if (first != null && first.getId() != null) {
                orderRepository.deleteById(first.getId());
            }
            userRepository.deleteById(user.getId());
        }
    }

    @Test
    void nullUserRoleIsRejectedByDatabaseNotNullConstraint() {
        String email = "null-role-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO users (email, password, role, fullname) VALUES (?, ?, NULL, ?)",
                email,
                "$2a$10$dummyhashfortesting0000000000000000000000000000000000",
                "Null Role User"));
    }

    @Test
    void usersPdfReportRendersAgainstMigratedPostgresSchema() {
        byte[] pdfBytes = userPdfReportService.generateUsersPdf();
        assertTrue(pdfBytes.length > 100, "Generated PDF report must be non-empty");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", header, "Report output must start with a valid PDF header");
    }
}
