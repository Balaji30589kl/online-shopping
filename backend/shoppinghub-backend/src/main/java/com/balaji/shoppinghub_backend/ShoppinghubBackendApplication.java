package com.balaji.shoppinghub_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Entry point. UserDetailsServiceAutoConfiguration is excluded because authentication is done
 * with our own JWT filter and UserService - Spring's default in-memory user (and the
 * "Using generated security password" log line it prints) is never used.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class ShoppinghubBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(ShoppinghubBackendApplication.class, args);
	}

}
