package kz.shymkent.smartcity.filestorage.infrastructure;

import kz.shymkent.smartcity.shared.exception.ValidationException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Decodes a picture and writes it anew: no hidden payload, no EXIF, no GPS. The size is checked before decoding. */
final class ImageCleaner {

    private static final long MAX_PIXELS = 24_000_000;
    private static final java.util.concurrent.Semaphore SLOTS = new java.util.concurrent.Semaphore(2, true);

    private ImageCleaner() {
    }

    static byte[] clean(byte[] data, String format) throws IOException {
        boolean acquired = false;
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReadersByFormatName(format);
            if (!readers.hasNext()) throw new ValidationException("The image cannot be read.");
            var reader = readers.next();
            try {
                reader.setInput(in, true, true);
                long width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width * height > MAX_PIXELS) {
                    throw new ValidationException("The image has too many pixels.");
                }
                acquired = SLOTS.tryAcquire(10, java.util.concurrent.TimeUnit.SECONDS);
                if (!acquired) throw new ValidationException("Too many uploads right now. Try again.");
                return write(upright(reader.read(0), format.equals("jpeg") ? orientation(data) : 1), format);
            } finally {
                reader.dispose();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } catch (ValidationException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ValidationException("The image cannot be read.");
        } finally {
            if (acquired) SLOTS.release();
        }
    }

    private static byte[] write(BufferedImage image, String format) throws IOException {
        var out = new ByteArrayOutputStream();
        var writer = ImageIO.getImageWritersByFormatName(format).next();
        try (var target = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(target);
            var param = writer.getDefaultWriteParam();
            if (format.equals("jpeg")) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.88f);
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** The camera's rotation lives in EXIF, so it is applied to the pixels before EXIF disappears. */
    private static BufferedImage upright(BufferedImage source, int orientation) {
        boolean alpha = source.getColorModel().hasAlpha() && orientation == 1;
        int w = source.getWidth(), h = source.getHeight();
        boolean swap = orientation == 6 || orientation == 8;
        var result = new BufferedImage(swap ? h : w, swap ? w : h, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        var t = new AffineTransform();
        if (orientation == 3) t.rotate(Math.PI, w / 2.0, h / 2.0);
        if (orientation == 6) { t.translate(h, 0); t.rotate(Math.PI / 2); }
        if (orientation == 8) { t.translate(0, w); t.rotate(-Math.PI / 2); }
        g.drawImage(source, t, null);
        g.dispose();
        return result;
    }

    static int orientation(byte[] d) {
        for (int i = 2; i + 10 < d.length && (d[i] & 255) == 255; ) {
            int marker = d[i + 1] & 255, size = (d[i + 2] & 255) << 8 | d[i + 3] & 255;
            if (marker == 0xDA) break;
            if (marker == 0xE1 && d[i + 4] == 'E' && d[i + 5] == 'x') return fromTiff(d, i + 10, i + 2 + size);
            i += 2 + size;
        }
        return 1;
    }

    private static int fromTiff(byte[] d, int base, int end) {
        if (base + 8 > d.length) return 1;
        boolean little = d[base] == 'I';
        long offset = number(d, base + 4, 4, little);
        long at = base + offset;
        if (offset > 65_535 || at + 2 > Math.min(end, d.length)) return 1;
        long count = number(d, (int) at, 2, little);
        for (int k = 0; k < count && at + 14 + 12L * k <= Math.min(end, d.length); k++) {
            int entry = (int) at + 2 + 12 * k;
            if (number(d, entry, 2, little) == 0x0112) {
                int value = (int) number(d, entry + 8, 2, little);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static long number(byte[] d, int at, int bytes, boolean little) {
        long v = 0;
        for (int i = 0; i < bytes; i++) v |= (long) (d[at + i] & 255) << 8 * (little ? i : bytes - 1 - i);
        return v;
    }
}
