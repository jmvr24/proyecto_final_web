package com.proyectoUltimo.Proyecto.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Local filesystem implementation of {@link ImageService} with magic-byte
 * allowlisting, raster image decodability checks, bounded size enforcement,
 * and path traversal protection.
 */
@Service
public class LocalImageServices implements ImageService {

    static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L;

    private static final byte[] PNG_MAGIC = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final String EMPTY_FILE_MESSAGE = "Debe seleccionar una imagen válida";
    private static final String MAX_SIZE_EXCEEDED_MESSAGE =
            "La imagen supera el tamaño máximo permitido de 5 MB";
    private static final String INVALID_FORMAT_MESSAGE =
            "Formato de imagen no permitido. Solo se aceptan JPG, PNG o WebP";

    private final Path uploadDirectory;

    @Autowired
    public LocalImageServices(@Value("${app.upload.dir:uploads/images}") String uploadDir) {
        if (uploadDir == null || uploadDir.isBlank()) {
            throw new IllegalArgumentException("Upload directory must not be blank");
        }
        this.uploadDirectory = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(EMPTY_FILE_MESSAGE);
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException(MAX_SIZE_EXCEEDED_MESSAGE);
        }

        byte[] content = readBoundedBytes(file);
        if (content.length == 0) {
            throw new IllegalArgumentException(EMPTY_FILE_MESSAGE);
        }

        String safeExtension = detectSafeExtension(content);
        String fileName = UUID.randomUUID() + safeExtension;

        Path baseDir = this.uploadDirectory.toAbsolutePath().normalize();
        Path target = baseDir.resolve(fileName).normalize();
        if (!target.startsWith(baseDir)) {
            throw new SecurityException("Ruta de archivo inválida");
        }

        try {
            Files.createDirectories(baseDir);
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new IllegalStateException("Error guardando la imagen", e);
        }

        return "/uploads/" + fileName;
    }

    private byte[] readBoundedBytes(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            long totalRead = 0;
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                totalRead += bytesRead;
                if (totalRead > MAX_FILE_SIZE_BYTES) {
                    throw new IllegalArgumentException(MAX_SIZE_EXCEEDED_MESSAGE);
                }
                outputStream.write(buffer, 0, bytesRead);
            }
            return outputStream.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Error leyendo el archivo de imagen", e);
        }
    }

    private String detectSafeExtension(byte[] content) {
        if (isJpegMagic(content) && isDecodableRasterImage(content)) {
            return ".jpg";
        }
        if (isPngMagic(content) && isDecodableRasterImage(content)) {
            return ".png";
        }
        if (isValidWebP(content)) {
            return ".webp";
        }
        throw new IllegalArgumentException(INVALID_FORMAT_MESSAGE);
    }

    private boolean isJpegMagic(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private boolean isPngMagic(byte[] bytes) {
        if (bytes.length < PNG_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (bytes[i] != PNG_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean isDecodableRasterImage(byte[] bytes) {
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(bytes)) {
            BufferedImage image = ImageIO.read(inputStream);
            return image != null && image.getWidth() > 0 && image.getHeight() > 0;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private boolean isValidWebP(byte[] bytes) {
        if (bytes.length < 16) {
            return false;
        }
        if (!matchesAscii(bytes, 0, "RIFF") || !matchesAscii(bytes, 8, "WEBP")) {
            return false;
        }
        long declaredRiffSize = readUnsignedLittleEndianInt(bytes, 4);
        if (declaredRiffSize != bytes.length - 8L) {
            return false;
        }
        boolean hasValidFourCc = matchesAscii(bytes, 12, "VP8 ")
                || matchesAscii(bytes, 12, "VP8L")
                || matchesAscii(bytes, 12, "VP8X");
        if (!hasValidFourCc) {
            return false;
        }
        if (bytes.length == 16) {
            return true;
        }
        if (bytes.length < 20) {
            return false;
        }
        long firstChunkSize = readUnsignedLittleEndianInt(bytes, 16);
        return firstChunkSize <= bytes.length - 20L;
    }

    private long readUnsignedLittleEndianInt(byte[] bytes, int offset) {
        return ((long) (bytes[offset] & 0xFF))
                | (((long) (bytes[offset + 1] & 0xFF)) << 8)
                | (((long) (bytes[offset + 2] & 0xFF)) << 16)
                | (((long) (bytes[offset + 3] & 0xFF)) << 24);
    }

    private boolean matchesAscii(byte[] bytes, int offset, String expected) {
        if (bytes.length < offset + expected.length()) {
            return false;
        }
        for (int i = 0; i < expected.length(); i++) {
            if ((bytes[offset + i] & 0xFF) != expected.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
