package com.jafethsoft.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos base de la especificacion OpenAPI 3 para JafethSoft Web API,
 * declarando el esquema de sesion por cookie {@code JSESSIONID} y la cabecera CSRF {@code X-XSRF-TOKEN}.
 */
@Configuration
public class OpenApiConfig {

    public static final String COOKIE_AUTH_SCHEME = "cookieAuth";
    public static final String CSRF_HEADER_SCHEME = "csrfToken";

    @Bean
    public OpenAPI jafethSoftOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("JafethSoft Web API")
                        .version("v1")
                        .description("API REST del monolito modular JafethSoft Web (Java 21 + Spring Boot 4.1)"))
                .components(new Components()
                        .addSecuritySchemes(COOKIE_AUTH_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name("JSESSIONID")
                                .description("Cookie de sesión HTTP server-side (HttpOnly; SameSite=Lax; Secure en prod)."))
                        .addSecuritySchemes(CSRF_HEADER_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-XSRF-TOKEN")
                                .description("Token CSRF SPA obtenido vía GET /api/v1/auth/csrf (cookie XSRF-TOKEN).")));
    }
}
