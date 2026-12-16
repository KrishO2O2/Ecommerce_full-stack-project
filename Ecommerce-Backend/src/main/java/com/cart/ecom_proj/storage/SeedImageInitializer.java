package com.cart.ecom_proj.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Ensures seeded product image keys exist in the active StorageService (local disk or S3)
 * without storing image blobs in PostgreSQL.
 */
@Component
@ConditionalOnBean(StorageService.class)
public class SeedImageInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedImageInitializer.class);
    private static final List<String> SEED_FILES = List.of(
            "macbook-air.jpg",
            "thinkpad-x1.jpg",
            "sony-xm5.jpg",
            "bose-qc-ultra.jpg",
            "galaxy-s25.jpg",
            "pixel-10-pro.jpg",
            "dell-monitor.jpg",
            "stem-rover.jpg",
            "merino-sweater.jpg"
    );

    private final StorageService storageService;

    public SeedImageInitializer(StorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String file : SEED_FILES) {
            String key = "seed/" + file;
            try {
                if (!storageService.exists(key)) {
                    ClassPathResource resource = new ClassPathResource("seed-images/" + file);
                    if (resource.exists()) {
                        storageService.storeBytes(key, resource.getContentAsByteArray(), "image/jpeg");
                    }
                }
            } catch (IOException | RuntimeException ex) {
                log.warn("Could not initialize seed image '{}': {}", key, ex.getMessage());
            }
        }
    }
}
