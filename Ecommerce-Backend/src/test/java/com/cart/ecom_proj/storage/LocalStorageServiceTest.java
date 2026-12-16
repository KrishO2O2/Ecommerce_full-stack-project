package com.cart.ecom_proj.storage;

import com.cart.ecom_proj.config.StorageProperties;
import com.cart.ecom_proj.exception.InvalidFileException;
import com.cart.ecom_proj.exception.StorageFileNotFoundException;
import com.cart.ecom_proj.exception.UnsupportedMediaTypeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalStorageService storageService;

    private static final byte[] PNG_MAGIC = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    };

    @BeforeEach
    void setUp() throws Exception {
        StorageProperties props = new StorageProperties();
        props.setLocalDir(tempDir.toString());
        props.setMaxFileBytes(1024L);
        storageService = new LocalStorageService(props);
        storageService.init();
    }

    @Test
    void storeAndLoadValidPngSucceeds() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "imageFile", "photo.png", "image/png", PNG_MAGIC);

        StoredObject stored = storageService.store(file, "products");

        assertThat(stored.key()).startsWith("products/").endsWith(".png");
        assertThat(stored.contentType()).isEqualTo("image/png");
        assertThat(storageService.exists(stored.key())).isTrue();

        Resource loaded = storageService.load(stored.key());
        assertThat(loaded.getContentAsByteArray()).isEqualTo(PNG_MAGIC);

        storageService.delete(stored.key());
        assertThat(storageService.exists(stored.key())).isFalse();
    }

    @Test
    void storeRejectsDisguisedSvgOrHtmlPayload() {
        MockMultipartFile malicious = new MockMultipartFile(
                "imageFile",
                "evil.png",
                "image/png",
                "<svg><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> storageService.store(malicious, "products"))
                .isInstanceOf(UnsupportedMediaTypeException.class);
    }

    @Test
    void storeRejectsOversizedFile() {
        byte[] oversized = new byte[2048];
        System.arraycopy(PNG_MAGIC, 0, oversized, 0, PNG_MAGIC.length);
        MockMultipartFile file = new MockMultipartFile("imageFile", "big.png", "image/png", oversized);

        assertThatThrownBy(() -> storageService.store(file, "products"))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    void loadRejectsPathTraversal() {
        assertThatThrownBy(() -> storageService.load("../../etc/passwd"))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    void loadMissingKeyThrowsNotFound() {
        assertThatThrownBy(() -> storageService.load("products/does-not-exist.png"))
                .isInstanceOf(StorageFileNotFoundException.class);
    }
}
