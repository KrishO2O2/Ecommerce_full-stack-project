package com.cart.ecom_proj.storage;

import com.cart.ecom_proj.config.StorageProperties;
import com.cart.ecom_proj.exception.StorageFileNotFoundException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "s3")
public class S3StorageService implements StorageService {

    private final S3Client s3Client;
    private final String bucket;
    private final long maxFileBytes;

    public S3StorageService(S3Client s3Client, StorageProperties properties) {
        this.s3Client = s3Client;
        this.bucket = properties.getS3().getBucket();
        this.maxFileBytes = properties.getMaxFileBytes();
    }

    @Override
    public StoredObject store(MultipartFile file, String keyPrefix) {
        ImageValidator.ValidatedImage validated = ImageValidator.validate(file, maxFileBytes);
        String normalizedPrefix = keyPrefix == null || keyPrefix.isBlank() ? "products" : keyPrefix.replaceAll("^/+|/+$", "");
        String key = normalizedPrefix + "/" + UUID.randomUUID() + validated.extension();

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(validated.contentType())
                .build();

        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(request, RequestBody.fromInputStream(in, file.getSize()));
            return new StoredObject(key, validated.safeFilename(), validated.contentType());
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to upload image to S3", ex);
        }
    }

    @Override
    public void storeBytes(String key, byte[] bytes, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(bytes));
    }

    @Override
    public Resource load(String key) {
        if (key == null || key.isBlank()) {
            throw new StorageFileNotFoundException("Image not found");
        }
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            return new InputStreamResource(s3Client.getObject(request));
        } catch (NoSuchKeyException ex) {
            throw new StorageFileNotFoundException("Image not found in S3 for key: " + key);
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new StorageFileNotFoundException("Image not found in S3 for key: " + key);
            }
            throw ex;
        }
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build());
    }

    @Override
    public boolean exists(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
            return true;
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                return false;
            }
            throw ex;
        }
    }
}
