package com.example.quranplatform.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI quranPlatformOpenApi() {
        final String scheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Quran & Tajweed Learning Platform API")
                        .version("v1")
                        .description("Backend API contract. Browser sessions use HttpOnly cookies issued by the backend-for-frontend auth endpoints (`/api/v1/auth/*`) with double-submit CSRF protection; OAuth2 bearer tokens are also accepted. Group-scoped authorization is enforced server-side. Error responses use RFC 9457 Problem Details with a stable `code` and `traceId`.")
                        .license(new License().name("Proprietary - project license TBD")))
                .addSecurityItem(new SecurityRequirement().addList(scheme))
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
