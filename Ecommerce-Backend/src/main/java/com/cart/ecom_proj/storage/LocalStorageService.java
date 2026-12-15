package com.cart.ecom_proj.storage;

import com.cart.ecom_proj.config.StorageProperties;
import com.cart.ecom_proj.exception.InvalidFileException;
import com.cart.ecom_proj.exception.StorageFileNotFoundException;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path rootLocation;
    private final long maxFileBytes;

    public LocalStorageService(StorageProperties properties) {
        this.rootLocation = Paths.get(properties.getLocalDir()).toAbsolutePath().normalize();
        this.maxFileBytes = properties.getMaxFileBytes();
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(rootLocation);
    }

    @Override
    public StoredObject store(MultipartFile file, String keyPrefix) {
        ImageValidator.ValidatedImage validated = ImageValidator.validate(file, maxFileBytes);
        String normalizedPrefix = keyPrefix == null || keyPrefix.isBlank() ? "products" : keyPrefix.replaceAll("^/+|/+$", "");
        String key = normalizedPrefix + "/" + UUID.randomUUID() + validated.extension();
        Path target = resolveSafePath(key);

        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredObject(key, validated.safeFilename(), validated.contentType());
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file locally", ex);
        }
    }

    @Override
    public void storeBytes(String key, byte[] bytes, String contentType) {
        Path target = resolveSafePath(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store bytes for key: " + key, ex);
        }
    }

    @Override
    public Resource load(String key) {
        if (key == null || key.isBlank()) {
            throw new StorageFileNotFoundException("Image not found");
        }
        Path file = resolveSafePath(key);
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new StorageFileNotFoundException("Image not found for key: " + key);
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new StorageFileNotFoundException("Invalid image key: " + key);
        }
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        Path file = resolveSafePath(key);
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to delete stored file: " + key, ex);
        }
    }

    @Override
    public boolean exists(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        return Files.exists(resolveSafePath(key));
    }

    private Path resolveSafePath(String key) {
        Path resolved = rootLocation.resolve(key).normalize();
        if (!resolved.startsWith(rootLocation)) {
            throw new InvalidFileException("Invalid storage path outside root directory");
        }
        return resolved;
    }
}
