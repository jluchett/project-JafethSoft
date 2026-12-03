package com.jafethsoft.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos base de la especificacion OpenAPI 3 para JafethSoft Web API.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI jafethSoftOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("JafethSoft Web API")
                        .version("v1")
                        .description("API REST del monolito modular JafethSoft Web (Java 21 + Spring Boot 4.1)"));
    }
}
