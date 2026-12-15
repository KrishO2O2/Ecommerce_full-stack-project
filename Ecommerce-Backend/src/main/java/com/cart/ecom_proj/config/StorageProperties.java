package com.cart.ecom_proj.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    private String type = "local";
    private String localDir = "./uploads";
    private long maxFileBytes = 5 * 1024 * 1024L;
    private S3 s3 = new S3();

    @Getter
    @Setter
    public static class S3 {
        private String bucket = "ecommerce-product-images";
        private String region = "us-east-1";
        private String endpoint;
        private boolean pathStyle = false;
        private String accessKeyId;
        private String secretAccessKey;
    }
}
