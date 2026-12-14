package com.documentorganizer.config;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI documentOrganizerApi() {
        return new OpenAPI().info(new Info().title("Personal Document Organizer API").version("1.0")
                .description("Public reads and registration; HTTP Basic authentication for writes and /api/profile. "
                        + "All API payloads are JSON. Files use Base64 content in JSON."))
                .components(new Components().addSecuritySchemes("basicAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("basic")));
    }

    @Bean
    public OpenApiCustomizer protectedOperations() {
        return api -> api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
            if (path.equals("/api/profile") || (!method.name().equals("GET") && !path.equals("/api/auth/register"))) {
                operation.addSecurityItem(new SecurityRequirement().addList("basicAuth"));
            }
        }));
    }
}
