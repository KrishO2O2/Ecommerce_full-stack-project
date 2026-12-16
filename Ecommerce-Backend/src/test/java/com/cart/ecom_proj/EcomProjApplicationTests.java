package com.cart.ecom_proj;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "app.jwt.secret=test-only-jwt-signing-key-at-least-32-bytes-long-123456")
class EcomProjApplicationTests {

	@Test
	void contextLoads() {
	}

}
