package com.cart.ecom_proj.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "E-Commerce Full-Stack API",
                version = "v1",
                description = "RESTful API for product catalog browsing, filtering, image storage, and catalog management."
        )
)
public class OpenApiConfig {
}
