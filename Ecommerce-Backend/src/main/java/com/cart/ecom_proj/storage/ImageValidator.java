package com.cart.ecom_proj.storage;

import com.cart.ecom_proj.exception.InvalidFileException;
import com.cart.ecom_proj.exception.UnsupportedMediaTypeException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * Validates uploaded product images by file presence, size limit, and magic-byte signature
 * rather than trusting the client-provided Content-Type header.
 */
public final class ImageValidator {

    private ImageValidator() {
    }

    public record ValidatedImage(String contentType, String extension, String safeFilename) {
    }

    public static ValidatedImage validate(MultipartFile file, long maxFileBytes) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Product image file is required and must not be empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new InvalidFileException("Image exceeds maximum allowed size of " + maxFileBytes + " bytes");
        }

        byte[] header = new byte[12];
        int bytesRead;
        try (InputStream in = file.getInputStream()) {
            bytesRead = in.read(header);
        } catch (IOException ex) {
            throw new InvalidFileException("Failed to read uploaded image file");
        }

        DetectedType detected = detectByMagicBytes(header, bytesRead);
        if (detected == null) {
            throw new UnsupportedMediaTypeException("Only PNG, JPEG, and WebP images are supported");
        }

        String rawName = Objects.requireNonNullElse(file.getOriginalFilename(), "image" + detected.extension());
        String baseName = rawName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (baseName.isBlank()) {
            baseName = "image" + detected.extension();
        }
        return new ValidatedImage(detected.mimeType(), detected.extension(), baseName);
    }

    private static DetectedType detectByMagicBytes(byte[] b, int len) {
        if (len >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return new DetectedType("image/png", ".png");
        }
        if (len >= 3
                && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new DetectedType("image/jpeg", ".jpg");
        }
        if (len >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return new DetectedType("image/webp", ".webp");
        }
        return null;
    }

    private record DetectedType(String mimeType, String extension) {
    }
}
