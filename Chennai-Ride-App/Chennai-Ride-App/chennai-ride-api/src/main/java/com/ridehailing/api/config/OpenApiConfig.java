package com.ridehailing.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI chennaiRideOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Chennai Ride App REST API")
                        .version("1.0.0")
                        .description("REST API and Swagger UI powered directly by the pure Java 17 "
                                + "chennai-ride-core OOP business engine (in-memory, seeded simulated clock).")
                        .contact(new Contact().name("Chennai Ride Engineering")))
                .components(new Components()
                        .addSecuritySchemes("DemoAdminKey", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Demo-Key")
                                .description("Protected development/demo key required to inspect ride OTPs")))
                .tags(List.of(
                        new Tag().name("Catalog").description("Supported vehicle types and Chennai Metro landmarks"),
                        new Tag().name("Customers").description("Customer registration, wallet management, and ride history"),
                        new Tag().name("Captains").description("Captain registration, KYC, availability, earnings, and ratings"),
                        new Tag().name("Rides").description("Fare estimates, booking, dispatch, lifecycle, payments, and ratings"),
                        new Tag().name("Reports & Notifications").description("Leaderboards, end-of-day financial reports, and notification history"),
                        new Tag().name("Dev & Simulation Tools").description("Protected demo OTP access, simulated clock, and UPI outage controls")
                ));
    }
}
