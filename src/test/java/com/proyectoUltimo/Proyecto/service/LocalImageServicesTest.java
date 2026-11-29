package com.proyectoUltimo.Proyecto.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalImageServicesTest {

    @TempDir
    Path tempDir;

    @Test
    void savesValidPngImageWithUuidFilenameInsideUploadDirectory() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] pngBytes = createValidImageBytes("png");
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "dish.png", "image/png", pngBytes);

        String url = service.save(file);

        assertSavedImageUrlAndContent(url, ".png", pngBytes);
    }

    @Test
    void savesValidJpegImageWithUuidFilenameInsideUploadDirectory() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] jpegBytes = createValidImageBytes("jpeg");
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "dish.jpeg", "image/jpeg", jpegBytes);

        String url = service.save(file);

        assertSavedImageUrlAndContent(url, ".jpg", jpegBytes);
    }

    @Test
    void savesValidMinimalWebpImageWithUuidFilenameInsideUploadDirectory() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] vp8lBytes = createValidVp8lWebpBytes();
        MockMultipartFile vp8lFile = new MockMultipartFile(
                "imagen", "dish-lossless.webp", "image/webp", vp8lBytes);

        String vp8lUrl = service.save(vp8lFile);
        assertSavedImageUrlAndContent(vp8lUrl, ".webp", vp8lBytes);

        byte[] vp8Bytes = createValidVp8WebpBytes();
        MockMultipartFile vp8File = new MockMultipartFile(
                "imagen", "dish-lossy.webp", "image/webp", vp8Bytes);

        String vp8Url = service.save(vp8File);
        assertSavedImageUrlAndContent(vp8Url, ".webp", vp8Bytes);
    }

    @Test
    void rejectsTruncatedAndSpoofedScriptWebpPayloadsWithoutWritingAnyFile() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());

        byte[] truncated16ByteWebp = new byte[] {
                'R', 'I', 'F', 'F',
                0x08, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P',
                'V', 'P', '8', ' '
        };
        MockMultipartFile truncatedFile = new MockMultipartFile(
                "imagen", "truncated.webp", "image/webp", truncated16ByteWebp);

        assertThatThrownBy(() -> service.save(truncatedFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        byte[] scriptBody = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        byte[] spoofedWebp = new byte[20 + scriptBody.length + (scriptBody.length & 1)];
        int riffSize = spoofedWebp.length - 8;
        spoofedWebp[0] = 'R'; spoofedWebp[1] = 'I'; spoofedWebp[2] = 'F'; spoofedWebp[3] = 'F';
        spoofedWebp[4] = (byte) (riffSize & 0xFF);
        spoofedWebp[5] = (byte) ((riffSize >> 8) & 0xFF);
        spoofedWebp[8] = 'W'; spoofedWebp[9] = 'E'; spoofedWebp[10] = 'B'; spoofedWebp[11] = 'P';
        spoofedWebp[12] = 'V'; spoofedWebp[13] = 'P'; spoofedWebp[14] = '8'; spoofedWebp[15] = ' ';
        spoofedWebp[16] = (byte) (scriptBody.length & 0xFF);
        System.arraycopy(scriptBody, 0, spoofedWebp, 20, scriptBody.length);

        MockMultipartFile spoofedFile = new MockMultipartFile(
                "imagen", "xss.webp", "image/webp", spoofedWebp);

        assertThatThrownBy(() -> service.save(spoofedFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        assertUploadDirectoryEmpty();
    }

    @Test
    void rejectsHtmlDisguisedAsPngWithoutWritingAnyFile() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] htmlPayload = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "evil.png", "image/png", htmlPayload);

        assertThatThrownBy(() -> service.save(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        assertUploadDirectoryEmpty();
    }

    @Test
    void rejectsSvgPayloadWithoutWritingAnyFile() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] svgPayload = "<svg onload=alert(1)></svg>".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "vector.svg", "image/svg+xml", svgPayload);

        assertThatThrownBy(() -> service.save(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        assertUploadDirectoryEmpty();
    }

    @Test
    void ignoresPathTraversalFilenameForValidPngAndRejectsFakeTraversalPayload() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] pngBytes = createValidImageBytes("png");
        MockMultipartFile validPngWithTraversalName = new MockMultipartFile(
                "imagen", "../../etc/passwd.png", "image/png", pngBytes);

        String url = service.save(validPngWithTraversalName);

        assertSavedImageUrlAndContent(url, ".png", pngBytes);
        assertThat(url).doesNotContain("..").doesNotContain("passwd");

        MockMultipartFile fakeHtmlWithTraversalName = new MockMultipartFile(
                "imagen", "../../evil.html", "text/html",
                "<html><body>pwned</body></html>".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.save(fakeHtmlWithTraversalName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        try (Stream<Path> files = Files.list(tempDir)) {
            assertThat(files).hasSize(1);
        }
    }

    @Test
    void rejectsEmptyAndNullFilesWithoutWritingAnyFile() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        MockMultipartFile emptyFile = new MockMultipartFile(
                "imagen", "empty.png", "image/png", new byte[0]);

        assertThatThrownBy(() -> service.save(emptyFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("imagen válida");

        assertThatThrownBy(() -> service.save(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("imagen válida");

        assertUploadDirectoryEmpty();
    }

    @Test
    void rejectsSpoofedMagicBytesThatCannotBeDecoded() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] spoofedPng = new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                '<', 's', 'c', 'r', 'i', 'p', 't', '>'
        };
        byte[] spoofedJpeg = new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF,
                '<', 'h', 't', 'm', 'l', '>'
        };
        byte[] spoofedWebp = "RIFF\u001D\u0000\u0000\u0000WEBP<script>alert(1)</script>"
                .getBytes(StandardCharsets.ISO_8859_1);

        assertThatThrownBy(() -> service.save(
                new MockMultipartFile("imagen", "fake.png", "image/png", spoofedPng)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.save(
                new MockMultipartFile("imagen", "fake.jpg", "image/jpeg", spoofedJpeg)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.save(
                new MockMultipartFile("imagen", "fake.webp", "image/webp", spoofedWebp)))
                .isInstanceOf(IllegalArgumentException.class);

        assertUploadDirectoryEmpty();
    }

    @Test
    void rejectsGifAndOversizedFilesWithoutWritingAnyFile() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] gifHeader = "GIF89a\u0001\u0000\u0001\u0000\u0000\u0000\u0000;"
                .getBytes(StandardCharsets.ISO_8859_1);
        MockMultipartFile gifFile = new MockMultipartFile(
                "imagen", "anim.gif", "image/gif", gifHeader);

        assertThatThrownBy(() -> service.save(gifFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Formato de imagen no permitido");

        byte[] oversized = new byte[(int) LocalImageServices.MAX_FILE_SIZE_BYTES + 1];
        MockMultipartFile oversizedFile = new MockMultipartFile(
                "imagen", "huge.png", "image/png", oversized);

        assertThatThrownBy(() -> service.save(oversizedFile))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");

        assertUploadDirectoryEmpty();
    }

    @Test
    void deletesUploadedImageFileInsideUploadDirectory() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        byte[] pngBytes = createValidImageBytes("png");
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "dish.png", "image/png", pngBytes);

        String url = service.save(file);
        String fileName = url.substring("/uploads/".length());
        Path savedFile = tempDir.resolve(fileName).toAbsolutePath().normalize();
        assertThat(savedFile).exists();

        service.delete(url);

        assertThat(savedFile).doesNotExist();
        assertThatCode(() -> service.delete(url)).doesNotThrowAnyException();
    }

    @Test
    void deleteIsNoOpForNullBlankAndStaticCatalogImagePaths() throws IOException {
        LocalImageServices service = new LocalImageServices(tempDir.toString());
        Path keepFile = tempDir.resolve("existing.png");
        Files.write(keepFile, createValidImageBytes("png"));

        assertThatCode(() -> service.delete(null)).doesNotThrowAnyException();
        assertThatCode(() -> service.delete("   ")).doesNotThrowAnyException();
        assertThatCode(() -> service.delete("/images/foo.png")).doesNotThrowAnyException();

        assertThat(keepFile).exists();
    }

    @Test
    void deleteRejectsPathTraversalWithoutDeletingFilesOutsideUploadDir() throws IOException {
        Path uploadDir = tempDir.resolve("uploads");
        Files.createDirectories(uploadDir);
        Path secretFile = tempDir.resolve("secret.txt");
        Files.writeString(secretFile, "do-not-delete", StandardCharsets.UTF_8);

        LocalImageServices service = new LocalImageServices(uploadDir.toString());

        assertThatThrownBy(() -> service.delete("../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.delete("/uploads/../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.delete("/uploads/..\\secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.delete("/uploads/nested/file.png"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.delete("/uploads/file\0.png"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(secretFile).exists();
        assertThat(Files.readString(secretFile, StandardCharsets.UTF_8)).isEqualTo("do-not-delete");
    }

    private byte[] createValidImageBytes(String format) throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFF3366);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        boolean written = ImageIO.write(image, format, outputStream);
        assertThat(written).isTrue();
        return outputStream.toByteArray();
    }

    private byte[] createValidVp8lWebpBytes() {
        // Minimal valid 1x1 VP8L WebP container (RIFF size = 26, VP8L chunk size = 13 + 1 pad byte)
        return new byte[] {
                'R', 'I', 'F', 'F',
                0x1A, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P',
                'V', 'P', '8', 'L',
                0x0D, 0x00, 0x00, 0x00,
                0x2F, 0x00, 0x00, 0x00, 0x00,
                0x07, 0x10, 0x11, 0x11, (byte) 0x88, (byte) 0x88, (byte) 0xFE, 0x07, 0x00
        };
    }

    private byte[] createValidVp8WebpBytes() {
        // Minimal valid 1x1 VP8 keyframe container (RIFF size = 22, VP8 chunk size = 10)
        return new byte[] {
                'R', 'I', 'F', 'F',
                0x16, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P',
                'V', 'P', '8', ' ',
                0x0A, 0x00, 0x00, 0x00,
                0x10, 0x00, 0x00,
                (byte) 0x9D, 0x01, 0x2A,
                0x01, 0x00, 0x01, 0x00
        };
    }

    private void assertSavedImageUrlAndContent(String url, String expectedExtension, byte[] expectedBytes)
            throws IOException {
        assertThat(url).startsWith("/uploads/").endsWith(expectedExtension);
        String fileName = url.substring("/uploads/".length());
        String uuidPart = fileName.substring(0, fileName.lastIndexOf('.'));
        assertThatCode(() -> UUID.fromString(uuidPart)).doesNotThrowAnyException();

        Path savedFile = tempDir.resolve(fileName).toAbsolutePath().normalize();
        Path normalizedTempDir = tempDir.toAbsolutePath().normalize();
        assertThat(savedFile).exists().isRegularFile();
        assertThat(savedFile.startsWith(normalizedTempDir)).isTrue();
        assertThat(savedFile.getParent()).isEqualTo(normalizedTempDir);
        assertThat(Files.readAllBytes(savedFile)).isEqualTo(expectedBytes);
    }

    private void assertUploadDirectoryEmpty() throws IOException {
        try (Stream<Path> files = Files.list(tempDir)) {
            assertThat(files).isEmpty();
        }
    }
}
