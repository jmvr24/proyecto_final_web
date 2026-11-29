package com.proyectoUltimo.Proyecto.service;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * JasperReports-backed implementation of {@link UserPdfReportService} that compiles
 * the classpath JRXML template once, caches logo bytes for safe reuse, and exports
 * the report into a byte array while ensuring JDBC connections are closed.
 */
@Service
public class UserPdfReportServiceImpl implements UserPdfReportService {

    private static final String REPORT_TEMPLATE_PATH = "users.jrxml";
    private static final String LOGO_RESOURCE_PATH = "logo_avenidarivera.jpeg";

    private final DataSource dataSource;
    private final Object reportLock = new Object();
    private final Object logoLock = new Object();

    private volatile JasperReport compiledReport;
    private volatile byte[] logoBytes;

    public UserPdfReportServiceImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public byte[] generateUsersPdf() {
        JasperReport report = getCompiledReport();
        byte[] logo = getLogoBytes();

        Map<String, Object> parameters = new HashMap<>();
        parameters.put("LOGO_STREAM", new ByteArrayInputStream(logo));

        try (Connection connection = dataSource.getConnection()) {
            JasperPrint jasperPrint = JasperFillManager.fillReport(report, parameters, connection);
            return JasperExportManager.exportReportToPdf(jasperPrint);
        } catch (JRException | SQLException ex) {
            throw new IllegalStateException("Failed to generate users PDF report", ex);
        }
    }

    private JasperReport getCompiledReport() {
        JasperReport current = this.compiledReport;
        if (current != null) {
            return current;
        }
        synchronized (reportLock) {
            current = this.compiledReport;
            if (current == null) {
                ClassPathResource resource = new ClassPathResource(REPORT_TEMPLATE_PATH);
                try (InputStream reportStream = resource.getInputStream()) {
                    current = JasperCompileManager.compileReport(reportStream);
                    this.compiledReport = current;
                } catch (IOException | JRException ex) {
                    throw new IllegalStateException("Failed to compile users report template", ex);
                }
            }
            return current;
        }
    }

    private byte[] getLogoBytes() {
        byte[] current = this.logoBytes;
        if (current != null) {
            return current;
        }
        synchronized (logoLock) {
            current = this.logoBytes;
            if (current == null) {
                ClassPathResource resource = new ClassPathResource(LOGO_RESOURCE_PATH);
                try (InputStream logoStream = resource.getInputStream()) {
                    current = logoStream.readAllBytes();
                    this.logoBytes = current;
                } catch (IOException ex) {
                    throw new IllegalStateException("Failed to load report logo resource", ex);
                }
            }
            return current;
        }
    }
}
