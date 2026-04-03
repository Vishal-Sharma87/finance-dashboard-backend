package com.vishalsharma.financedashboardbackend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfigs {

    @Bean
    public OpenAPI financeDashboardOpenAPI() {
        // 1. define the security scheme (telling swagger we use bearer tokens)
        SecurityScheme securityScheme = new SecurityScheme()
                .name("Bearer Authentication")
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT");

        // 2. tell swagger to apply this security to all our endpoints globally
        SecurityRequirement securityRequirement = new SecurityRequirement()
                .addList("Bearer Authentication");

        // 3. build the actual config object
        return new OpenAPI()
                .info(new Info()
                        .title("Finance Dashboard API")
                        .description("Backend APIs for the Zorvyn Finance Dashboard assessment")
                        .version("1.0"))
                .components(new Components().addSecuritySchemes("Bearer Authentication", securityScheme))
                .addSecurityItem(securityRequirement);
    }
}