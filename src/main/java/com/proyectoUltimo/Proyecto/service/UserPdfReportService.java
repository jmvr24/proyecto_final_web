package com.proyectoUltimo.Proyecto.service;

/**
 * Contract for generating PDF reports of registered users.
 */
public interface UserPdfReportService {

    /**
     * Renders the registered users report to PDF bytes.
     *
     * @return generated PDF document bytes
     */
    byte[] generateUsersPdf();
}
