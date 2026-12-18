package com.careeros;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@io.swagger.v3.oas.annotations.security.SecurityScheme(name = "accessToken",
    type = io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class CareerOsApplication {
    public static void main(String[] args) {
        SpringApplication.run(CareerOsApplication.class, args);
    }
}
