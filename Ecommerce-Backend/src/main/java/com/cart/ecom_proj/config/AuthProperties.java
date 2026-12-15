package com.cart.ecom_proj.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    private boolean cookieSecure = false;
    private String cookieSameSite = "Lax";
    private int loginRateLimitPerMinute = 10;
    private BootstrapAdmin bootstrapAdmin = new BootstrapAdmin();

    @Getter
    @Setter
    public static class BootstrapAdmin {
        private String email;
        private String password;
        private String fullName = "Store Admin";
    }
}
