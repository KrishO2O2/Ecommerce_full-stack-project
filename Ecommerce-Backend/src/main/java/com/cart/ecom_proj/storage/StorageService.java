package com.cart.ecom_proj.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    StoredObject store(MultipartFile file, String keyPrefix);

    void storeBytes(String key, byte[] bytes, String contentType);

    Resource load(String key);

    void delete(String key);

    boolean exists(String key);
}
