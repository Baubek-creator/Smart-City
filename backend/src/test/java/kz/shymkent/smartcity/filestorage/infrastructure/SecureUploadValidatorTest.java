package kz.shymkent.smartcity.filestorage.infrastructure;

import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class SecureUploadValidatorTest {
    private final SecureUploadValidator validator = new SecureUploadValidator(false, "localhost", 3310, new MockEnvironment());

    private static byte[] picture(String format, int w, int h) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }

    private SecureUploadValidator.CheckedFile check(byte[] data, String name, String type) {
        return validator.check(new ByteArrayInputStream(data), data.length, name, type);
    }

    @Test void validPngGetsCanonicalSafeName() throws Exception {
        var file = check(picture("png", 8, 8), "../../photo.png", "image/png");
        assertEquals("attachment.png", file.safeName());
        assertEquals("image/png", file.contentType());
    }

    @Test void htmlIsRejectedEvenBehindAPngSignature() throws Exception {
        byte[] html = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        assertThrows(ValidationException.class, () -> check(html, "safe.png", "image/png"));
        byte[] disguised = Arrays.copyOf(picture("png", 8, 8), 8 + html.length);
        System.arraycopy(html, 0, disguised, 8, html.length);
        assertThrows(ValidationException.class, () -> check(disguised, "safe.png", "image/png"));
    }

    @Test void trailingPayloadDisappears() throws Exception {
        byte[] png = picture("png", 8, 8), extra = "<?php system(1); ?>".getBytes(StandardCharsets.UTF_8);
        byte[] both = Arrays.copyOf(png, png.length + extra.length);
        System.arraycopy(extra, 0, both, png.length, extra.length);
        assertFalse(new String(check(both, "a.png", "image/png").bytes(), StandardCharsets.ISO_8859_1).contains("php"));
    }

    @Test void extensionAndTypeMustMatchTheContent() throws Exception {
        byte[] png = picture("png", 8, 8);
        assertThrows(ValidationException.class, () -> check(png, "a.php", "image/png"));
        assertThrows(ValidationException.class, () -> check(png, "a.png", "image/jpeg"));
    }

    @Test void hugeCanvasIsRefusedBeforeDecoding() throws Exception {
        byte[] png = picture("png", 8, 8);
        java.nio.ByteBuffer.wrap(png).putInt(16, 60_000).putInt(20, 60_000);
        var crc = new java.util.zip.CRC32();
        crc.update(png, 12, 17);
        java.nio.ByteBuffer.wrap(png).putInt(29, (int) crc.getValue());
        assertThrows(ValidationException.class, () -> check(png, "a.png", "image/png"));
    }

    @Test void exifIsRemovedAndRotationApplied() throws Exception {
        byte[] jpeg = picture("jpeg", 40, 20);
        byte[] tiff = {'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 1, 18, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};
        var out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(0xFF); out.write(0xE1); out.write(0); out.write(tiff.length + 2);
        out.write(tiff);
        out.write(jpeg, 2, jpeg.length - 2);
        byte[] clean = check(out.toByteArray(), "a.jpg", "image/jpeg").bytes();
        assertFalse(new String(clean, StandardCharsets.ISO_8859_1).contains("Exif"));
        var image = ImageIO.read(new ByteArrayInputStream(clean));
        assertEquals(20, image.getWidth());
        assertEquals(40, image.getHeight());
    }

    @Test void sizeLimits() throws Exception {
        byte[] png = picture("png", 8, 8);
        assertThrows(ValidationException.class, () -> validator.check(new ByteArrayInputStream(png), png.length + 1, "a.png", "image/png"));
        assertThrows(ValidationException.class,
                () -> validator.check(new ByteArrayInputStream(png), SecureUploadValidator.MAX_BYTES + 1L, "a.png", "image/png"));
    }
}
