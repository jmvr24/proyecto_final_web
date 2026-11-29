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
        byte[] webpBytes = createValidMinimalWebpBytes("VP8 ");
        MockMultipartFile file = new MockMultipartFile(
                "imagen", "dish.webp", "image/webp", webpBytes);

        String url = service.save(file);

        assertSavedImageUrlAndContent(url, ".webp", webpBytes);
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

    private byte[] createValidImageBytes(String format) throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFF3366);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        boolean written = ImageIO.write(image, format, outputStream);
        assertThat(written).isTrue();
        return outputStream.toByteArray();
    }

    private byte[] createValidMinimalWebpBytes(String fourCc) {
        byte[] fourCcBytes = fourCc.getBytes(StandardCharsets.US_ASCII);
        return new byte[] {
                'R', 'I', 'F', 'F',
                0x10, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P',
                fourCcBytes[0], fourCcBytes[1], fourCcBytes[2], fourCcBytes[3],
                0x04, 0x00, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00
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
