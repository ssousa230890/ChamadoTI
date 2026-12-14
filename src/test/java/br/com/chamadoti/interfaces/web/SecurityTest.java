package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.service.UsuarioService;
import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import com.fasterxml.jackson.databind.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest(classes=AplicacaoWeb.class,properties="spring.datasource.url=jdbc:h2:mem:securitytest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.context.annotation.Import(SecurityTest.InspecaoSql.class)
class SecurityTest {
    static class CapturaSql implements org.hibernate.resource.jdbc.spi.StatementInspector {
        private final ThreadLocal<List<String>> consultas = new ThreadLocal<>();
        void iniciar() { consultas.set(new ArrayList<>()); }
        List<String> finalizar() { var resultado=List.copyOf(consultas.get());consultas.remove();return resultado; }
        @Override public String inspect(String sql) { var lista=consultas.get();if(lista!=null)lista.add(sql);return sql; }
    }
    @org.springframework.boot.test.context.TestConfiguration
    static class InspecaoSql {
        @org.springframework.context.annotation.Bean CapturaSql capturaSql() { return new CapturaSql(); }
        @org.springframework.context.annotation.Bean
        org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer inspecionar(CapturaSql captura) {
            return propriedades -> propriedades.put("hibernate.session_factory.statement_inspector",captura);
        }
    }
    static final String SENHA="TesteSeguro@2026";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioJpaRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired UsuarioService service;
    @Autowired br.com.chamadoti.application.service.AuthService authService;
    @Autowired br.com.chamadoti.application.service.ChamadoService chamadoService;
    @Autowired CapturaSql capturaSql;

    @Test void validacaoBearerSelecionaApenasOsCincoCamposDeAutenticacao() throws Exception {
        var cadastro=criar("TECNICO");String email=cadastro.get("email").asText();
        var registro=usuarios.findByEmail(email).orElseThrow();
        registro.foto="data:image/jpeg;base64,"+"A".repeat(60000);usuarios.saveAndFlush(registro);
        String token=login(email);
        List<String> consultas;
        capturaSql.iniciar();
        try {
            mvc.perform(get("/api/categorias").header("Authorization","Bearer "+token)).andExpect(status().isOk());
        } finally { consultas=capturaSql.finalizar(); }
        var identidade=consultas.stream().map(s->s.toLowerCase(Locale.ROOT))
                .filter(s->s.startsWith("select ")&&s.contains(" from usuario ")).toList();
        assertTrue(identidade.size()>=2,"Conversor JWT e validação do serviço devem usar a projeção.");
        for(String sql:identidade){
            assertFalse(sql.contains("foto"),sql);assertFalse(sql.contains("senha_hash"),sql);
            assertEquals(5,sql.substring(7,sql.indexOf(" from ")).split(",").length,sql);
            assertTrue(sql.contains("versao_autenticacao"),sql);
        }
    }

    @Test void anonimoRecebeProblemDetailEInterfaceContinuaPublica() throws Exception {
        mvc.perform(get("/api/chamados")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401)).andExpect(header().string("WWW-Authenticate","Bearer"));
        mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(header().exists("Content-Security-Policy"));
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test void loginValidoEInvalidoSemExporSenha() throws Exception {
        var r=mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("email","admin@chamadoti.local","senha","ChamadoTI@2026"))))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.usuario.perfil").value("ADMIN"))
                .andExpect(jsonPath("$.usuario.senhaHash").doesNotExist()).andReturn();
        String token=json.readTree(r.getResponse().getContentAsByteArray()).get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isOk());
        for(String email:List.of("admin@chamadoti.local","inexistente@example.com")) {
            mvc.perform(post("/api/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"senha","errada"))))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test void cadastroExclusivoAdminNormalizaEmailECriptografa() throws Exception {
        var u=criar("SOLICITANTE");String email=u.get("email").asText();
        var salvo=usuarios.findByEmail(email).orElseThrow();
        assertNotEquals(SENHA,salvo.senhaHash);assertTrue(encoder.matches(SENHA,salvo.senhaHash));
        mvc.perform(post("/api/usuarios").with(user(email).roles("SOLICITANTE")).contentType("application/json").content(dados(email,"ADMIN")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(post("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json")
                .content(dados(email.toUpperCase(Locale.ROOT),"SOLICITANTE"))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].senhaHash").doesNotExist());
    }

    @Test void solicitanteSoVePropriosChamadosENaoPodeResolver() throws Exception {
        var a=criar("SOLICITANTE");var b=criar("SOLICITANTE");String ta=login(a.get("email").asText()),tb=login(b.get("email").asText());
        var r=mvc.perform(post("/api/chamados").header("Authorization","Bearer "+ta).contentType("application/json")
                .content("{\"titulo\":\"Conexão\",\"descricao\":\"Ação de teste\",\"nome\":\"Outro\",\"email\":\"admin@chamadoti.local\",\"prioridade\":\"MEDIA\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.solicitante.email").value(a.get("email").asText())).andReturn();
        long id=json.readTree(r.getResponse().getContentAsByteArray()).get("id").asLong();
        mvc.perform(get("/api/chamados/"+id).header("Authorization","Bearer "+tb)).andExpect(status().isForbidden());
        mvc.perform(get("/api/chamados").header("Authorization","Bearer "+tb)).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        mvc.perform(post("/api/chamados/"+id+"/resolver").header("Authorization","Bearer "+ta).contentType("application/json").content("{\"resolucao\":\"Teste\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/chamados/"+id+"/tecnico").header("Authorization","Bearer "+ta).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/chamados/"+id+"/cancelar").header("Authorization","Bearer "+tb)).andExpect(status().isForbidden());
    }

    @Test void tecnicoAssumeEResolveSemPoderGerenciarUsuarios() throws Exception {
        String token=login("tecnico@chamadoti.local");
        var r=mvc.perform(post("/api/chamados").header("Authorization","Bearer "+token).contentType("application/json")
                .content("{\"titulo\":\"Rede\",\"descricao\":\"Sem acesso\",\"prioridade\":\"ALTA\"}")).andExpect(status().isCreated()).andReturn();
        long id=json.readTree(r.getResponse().getContentAsByteArray()).get("id").asLong();
        mvc.perform(post("/api/chamados/"+id+"/status").header("Authorization","Bearer "+token).contentType("application/json").content("{\"status\":\"EM_TRIAGEM\"}")).andExpect(status().isOk());
        var outro=criar("TECNICO");
        mvc.perform(post("/api/chamados/"+id+"/tecnico").header("Authorization","Bearer "+token).contentType("application/json")
                .content("{\"tecnicoId\":"+outro.get("id").asLong()+"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/chamados/"+id+"/tecnico").header("Authorization","Bearer "+token).contentType("application/json").content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tecnico.usuarioId").isNumber());
        mvc.perform(post("/api/chamados/"+id+"/resolver").header("Authorization","Bearer "+token).contentType("application/json").content("{\"resolucao\":\"Conexão restaurada\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }

    @Test void desativacaoEAlteracaoPerfilRevogamToken() throws Exception {
        var u=criar("TECNICO");long id=u.get("id").asLong();String token=login(u.get("email").asText());
        mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json")
                .content("{\"nome\":\"Perfil alterado\",\"perfil\":\"SOLICITANTE\",\"ativo\":true}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
        token=login(u.get("email").asText());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(jsonPath("$.perfil").value("SOLICITANTE"));
        mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json")
                .content("{\"nome\":\"Conta inativa\",\"perfil\":\"SOLICITANTE\",\"ativo\":false}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",u.get("email").asText(),"senha",SENHA))))
                .andExpect(status().isUnauthorized());
    }

    @Test void trocaSenhaELogoutInvalidamTokens() throws Exception {
        var u=criar("SOLICITANTE");String email=u.get("email").asText(),token=login(email);
        mvc.perform(put("/api/auth/senha").header("Authorization","Bearer "+token).contentType("application/json")
                .content(json.writeValueAsString(Map.of("senhaAtual",SENHA,"novaSenha","OutraSenha@2026"))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
        var r=mvc.perform(post("/api/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"senha","OutraSenha@2026"))))
                .andExpect(status().isOk()).andReturn();
        token=json.readTree(r.getResponse().getContentAsByteArray()).get("accessToken").asText();
        mvc.perform(post("/api/auth/logout").header("Authorization","Bearer "+token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
    }

    @Test void tokenExpiradoAdulteradoEAudienciaIncorretaSaoRejeitados() throws Exception {
        String valido=login("admin@chamadoti.local");
        String[] partes=valido.split("\\.");partes[1]=Base64.getUrlEncoder().withoutPadding().encodeToString("{\"sub\":\"invasor\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        List<String> invalidos=List.of(String.join(".",partes),tokenTeste("chamadoti",Instant.now().minusSeconds(120)),tokenTeste("outra-api",Instant.now().plusSeconds(300)),"nao-e-jwt");
        for(String token:invalidos)mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test @WithMockUser(username="solicitante@chamadoti.local",roles="SOLICITANTE")
    void autorizacaoTambemProtegeServicoDireto() {
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->service.listar(Pageable.unpaged()));
    }

    @Test void consoleAutenticaERevogacaoBloqueiaServicoDireto() throws Exception {
        var u=criar("SOLICITANTE");
        var context=org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authService.autenticarConsole(u.get("email").asText(),SENHA));
        org.springframework.security.core.context.SecurityContextHolder.setContext(context);
        try {
            assertNotNull(chamadoService.listar());authService.logout();
            assertThrows(org.springframework.security.core.AuthenticationException.class,()->chamadoService.listar());
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
    }

    @Test void redefinicaoAdministrativaRevogaTokens() throws Exception {
        var u=criar("SOLICITANTE");String token=login(u.get("email").asText());
        mvc.perform(put("/api/usuarios/"+u.get("id").asLong()+"/senha").with(user("admin@chamadoti.local").roles("ADMIN"))
                .contentType("application/json").content("{\"senha\":\"NovaSenhaAdmin@2026\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("email",u.get("email").asText(),"senha","NovaSenhaAdmin@2026"))))
                .andExpect(status().isOk());
    }

    @Test void naoRemoveProprioAdministradorENaoAceitaSenhaMaiorQue72Bytes() throws Exception {
        long id=usuarios.findByEmail("admin@chamadoti.local").orElseThrow().id;
        mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json")
                .content("{\"nome\":\"Admin\",\"perfil\":\"SOLICITANTE\",\"ativo\":false}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json")
                .content(json.writeValueAsString(Map.of("nome","Teste","email","longa@example.com","senha","á".repeat(40),"perfil","SOLICITANTE"))))
                .andExpect(status().isUnprocessableEntity());
    }

    private JsonNode criar(String perfil) throws Exception {
        String email="u"+UUID.randomUUID()+"@example.com";
        var r=mvc.perform(post("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(dados(email,perfil)))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsByteArray());
    }
    private String dados(String email,String perfil) throws Exception {
        return json.writeValueAsString(Map.of("nome","José Teste","email",email,"senha",SENHA,"perfil",perfil,"especialidade","Redes"));
    }
    private String login(String email) throws Exception {
        String senha=email.endsWith("@chamadoti.local")?"ChamadoTI@2026":SENHA;
        var r=mvc.perform(post("/api/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"senha",senha))))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsByteArray()).get("accessToken").asText();
    }
    private String tokenTeste(String audience,Instant expira) {
        var c=JwtClaimsSet.builder().issuer("chamadoti").subject("admin@chamadoti.local").audience(List.of(audience))
                .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expira).claim("ver",0).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),c)).getTokenValue();
    }
}
