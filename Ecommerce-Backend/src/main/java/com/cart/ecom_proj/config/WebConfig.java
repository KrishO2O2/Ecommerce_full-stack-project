package com.cart.ecom_proj.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC configuration placeholder; CORS is configured centrally via
 * CorsConfigurationSource in SecurityConfig so preflight requests are handled
 * before Spring Security filters.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
}
