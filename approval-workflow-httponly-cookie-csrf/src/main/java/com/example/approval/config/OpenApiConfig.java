package com.example.approval.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;

/**
 * The JWT travels in the HttpOnly cookie (the browser sends it automatically).
 * This scheme documents the CSRF header. Swagger UI also fills it automatically
 * because springdoc.swagger-ui.csrf.enabled=true.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Approval Workflow Management System API",
                version = "1.0.0",
                description = """
                        Spring Boot + MongoDB Approval Workflow REST API using HttpOnly cookie JWT authentication and CSRF protection.

                        **Authentication & CSRF Flow:**
                        1. Opening Swagger UI or calling `GET /api/auth/csrf` sets the readable `XSRF-TOKEN` cookie.
                        2. Call `POST /api/auth/login` with email and password (`Password@123` for seeded users). The JWT is stored in an `HttpOnly` `accessToken` cookie (never in the response body).
                        3. Subsequent browser/Swagger UI calls automatically send `accessToken`, and Swagger UI copies `XSRF-TOKEN` into the `X-XSRF-TOKEN` header on POST/PUT/PATCH/DELETE requests.
                        4. Call `POST /api/auth/logout` to clear the `accessToken` cookie."""),
        tags = {
                @Tag(name = "Authentication", description = "CSRF token issuance, user registration, login, and logout"),
                @Tag(name = "Users", description = "Current profile and ADMIN user management endpoints"),
                @Tag(name = "Requests", description = "Approval request CRUD, search, and workflow lifecycle transitions")
        })
@SecurityScheme(
        name = "csrfToken",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "X-XSRF-TOKEN",
        description = "CSRF token copied from the XSRF-TOKEN cookie (sent automatically by Swagger UI)")
public class OpenApiConfig {
}
