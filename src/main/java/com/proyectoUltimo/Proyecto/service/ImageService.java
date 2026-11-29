package com.proyectoUltimo.Proyecto.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Contract for storing and deleting product image assets.
 */
public interface ImageService {

    /**
     * Validates and stores an uploaded image file and returns its public URL path.
     */
    String save(MultipartFile file);

    /**
     * Deletes a previously uploaded image file identified by its stored public path.
     * Implementations must safely ignore null, blank, or static catalog paths.
     */
    void delete(String storedPath);
}
