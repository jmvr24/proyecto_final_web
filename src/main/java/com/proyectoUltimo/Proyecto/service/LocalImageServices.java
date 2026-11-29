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

    @Override
    public void delete(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        if (storedPath.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Ruta de imagen inválida");
        }

        String candidate = storedPath.trim();
        if (candidate.startsWith("/images/")) {
            return;
        }
        if (candidate.startsWith("/uploads/")) {
            candidate = candidate.substring("/uploads/".length());
        }

        if (candidate.isEmpty()
                || ".".equals(candidate)
                || candidate.contains("..")
                || candidate.contains("/")
                || candidate.contains("\\")
                || candidate.contains(":")) {
            throw new IllegalArgumentException("Ruta de imagen inválida");
        }

        Path baseDir = this.uploadDirectory.toAbsolutePath().normalize();
        Path target = baseDir.resolve(candidate).normalize();
        if (!target.startsWith(baseDir) || !baseDir.equals(target.getParent())) {
            throw new IllegalArgumentException("Ruta de imagen inválida");
        }

        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new IllegalStateException("Error eliminando la imagen", e);
        }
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
        if (bytes.length < 25) {
            return false;
        }
        if (!matchesAscii(bytes, 0, "RIFF") || !matchesAscii(bytes, 8, "WEBP")) {
            return false;
        }
        long declaredRiffSize = readUnsignedLittleEndianInt(bytes, 4);
        if (declaredRiffSize != bytes.length - 8L) {
            return false;
        }
        long firstChunkSize = readUnsignedLittleEndianInt(bytes, 16);
        long paddedFirstChunkSize = firstChunkSize + (firstChunkSize & 1L);
        if (firstChunkSize <= 0 || paddedFirstChunkSize > bytes.length - 20L) {
            return false;
        }

        if (matchesAscii(bytes, 12, "VP8 ")) {
            return paddedFirstChunkSize == bytes.length - 20L
                    && isValidVp8Bitstream(bytes, 20, firstChunkSize);
        }
        if (matchesAscii(bytes, 12, "VP8L")) {
            return paddedFirstChunkSize == bytes.length - 20L
                    && isValidVp8lBitstream(bytes, 20, firstChunkSize);
        }
        if (matchesAscii(bytes, 12, "VP8X")) {
            return isValidVp8xContainer(bytes, firstChunkSize);
        }
        return false;
    }

    private boolean isValidVp8Bitstream(byte[] bytes, int payloadOffset, long chunkSize) {
        if (chunkSize < 10 || bytes.length < payloadOffset + 10) {
            return false;
        }
        // RFC 6386: bit 0 of frame tag must be 0 (keyframe) and bytes 3..5 must be 0x9D 0x01 0x2A
        if ((bytes[payloadOffset] & 0x01) != 0) {
            return false;
        }
        if ((bytes[payloadOffset + 3] & 0xFF) != 0x9D
                || (bytes[payloadOffset + 4] & 0xFF) != 0x01
                || (bytes[payloadOffset + 5] & 0xFF) != 0x2A) {
            return false;
        }
        int width = ((bytes[payloadOffset + 6] & 0xFF) | ((bytes[payloadOffset + 7] & 0xFF) << 8)) & 0x3FFF;
        int height = ((bytes[payloadOffset + 8] & 0xFF) | ((bytes[payloadOffset + 9] & 0xFF) << 8)) & 0x3FFF;
        return width > 0 && height > 0;
    }

    private boolean isValidVp8lBitstream(byte[] bytes, int payloadOffset, long chunkSize) {
        if (chunkSize < 5 || bytes.length < payloadOffset + 5) {
            return false;
        }
        // RFC 9649: signature byte 0x2F and 3-bit version (MSB of byte 4) must be 0
        return (bytes[payloadOffset] & 0xFF) == 0x2F
                && (bytes[payloadOffset + 4] & 0xE0) == 0;
    }

    private boolean isValidVp8xContainer(byte[] bytes, long vp8xChunkSize) {
        if (vp8xChunkSize != 10 || bytes.length < 38) {
            return false;
        }
        // Reserved bits in flags byte (bits 7, 6, 0) and reserved 24-bit field must be 0
        if ((bytes[20] & 0xC1) != 0 || bytes[21] != 0 || bytes[22] != 0 || bytes[23] != 0) {
            return false;
        }

        int offset = 30;
        boolean hasValidImageChunk = false;
        while (offset < bytes.length) {
            if (offset + 8 > bytes.length) {
                return false;
            }
            long chunkSize = readUnsignedLittleEndianInt(bytes, offset + 4);
            long paddedSize = chunkSize + (chunkSize & 1L);
            if (chunkSize == 0 || paddedSize > bytes.length - (offset + 8L)) {
                return false;
            }
            int payloadOffset = offset + 8;
            if (matchesAscii(bytes, offset, "VP8 ")) {
                if (!isValidVp8Bitstream(bytes, payloadOffset, chunkSize)) {
                    return false;
                }
                hasValidImageChunk = true;
            } else if (matchesAscii(bytes, offset, "VP8L")) {
                if (!isValidVp8lBitstream(bytes, payloadOffset, chunkSize)) {
                    return false;
                }
                hasValidImageChunk = true;
            } else if (matchesAscii(bytes, offset, "ANIM")) {
                if (chunkSize != 6) {
                    return false;
                }
                hasValidImageChunk = true;
            }
            offset = (int) (payloadOffset + paddedSize);
        }
        return hasValidImageChunk;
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
