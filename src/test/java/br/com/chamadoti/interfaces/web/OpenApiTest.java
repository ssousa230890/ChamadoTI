package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.config.AplicacaoWeb;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties="spring.datasource.url=jdbc:h2:mem:openapitest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc @ActiveProfiles("test")
class OpenApiTest {
    @Autowired MockMvc mvc;

    @Test void documentacaoPublicaDefineBearerELoginSemAutorizacao() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/chamados'].get.parameters[?(@.name == 'page')]").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/artigos']").exists())
                .andExpect(jsonPath("$.paths['/api/categorias/{id}/sla']").exists())
                .andExpect(jsonPath("$.paths['/api/dashboard'].get.deprecated").value(true))
                .andExpect(jsonPath("$.paths['/api/dashboard/executivo'].get.deprecated").value(true));
    }

    @Test void interfaceSwaggerPublicaNaoLiberaApiProtegida() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",org.hamcrest.Matchers.containsString("style-src 'self' 'unsafe-inline'")));
        mvc.perform(get("/itsm.js")).andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("unsafe-inline"))));
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/artigos")).andExpect(status().isUnauthorized());
    }
}
