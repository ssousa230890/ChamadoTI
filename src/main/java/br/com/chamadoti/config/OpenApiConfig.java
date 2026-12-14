package br.com.chamadoti.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean OpenAPI documentacao() {
        return new OpenAPI().info(new Info().title("ChamadoTI — API ITSM").version("1.0.0")
                .description("Faça login em /api/auth/login e informe o accessToken em Authorize. "
                        + "As operações respeitam o perfil e a propriedade dos chamados. Datas usam o fuso configurado na aplicação."))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean OpenApiCustomizer loginPublico() {
        return api -> {
            var login = api.getPaths().get("/api/auth/login");
            if (login != null && login.getPost() != null) login.getPost().setSecurity(java.util.List.of());
        };
    }
}
