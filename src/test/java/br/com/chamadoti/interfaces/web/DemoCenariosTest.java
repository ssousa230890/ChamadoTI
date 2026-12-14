package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.config.AplicacaoWeb;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties={
    "spring.datasource.url=jdbc:h2:mem:demo-renovacao;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.flyway.locations=classpath:db/migration,classpath:db/demo,classpath:db/showcase"})
@AutoConfigureMockMvc @ActiveProfiles({"test","showcase"}) @Import(DemoCenariosTest.Tempo.class)
@Transactional @WithMockUser(username="admin@chamadoti.local",roles="ADMIN")
class DemoCenariosTest {
    static class Relogio extends Clock {
        Instant instante=Instant.now();
        public ZoneId getZone(){return ZoneId.of("America/Sao_Paulo");}
        public Clock withZone(ZoneId zona){return Clock.fixed(instante,zona);}
        public Instant instant(){return instante;}
    }
    @TestConfiguration static class Tempo { @Bean @Primary Relogio relogio(){return new Relogio();} }
    @Autowired Relogio clock;@Autowired MockMvc mvc;@Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;@Autowired Flyway flyway;
    @Autowired jakarta.persistence.EntityManager em;
    static final String ENDPOINT="/api/admin/demo/renovar-cenarios";
    @BeforeEach void envelhecer(){
        var referencia=jdbc.queryForObject("select max(referencia_em) from demo_cenario",LocalDateTime.class);
        clock.instante=referencia.plusDays(90).atZone(clock.getZone()).toInstant();
    }
    private JsonNode renovar()throws Exception {
        return json.readTree(mvc.perform(post(ENDPOINT)).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse().getContentAsString());
    }
    @Test void renovaSomenteSeedsPreservaMetricasEPermiteRepetir()throws Exception {
        assertEquals(24,jdbc.queryForObject("select count(*) from demo_cenario",Integer.class));
        long historicos=jdbc.queryForObject("select count(*) from historico",Long.class);
        // Mesmo título e mesmo solicitante não tornam um chamado novo demonstrativo.
        var novo=json.readTree(mvc.perform(post("/api/chamados").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
            .contentType("application/json").content("{\"titulo\":\"Solicitar acesso à pasta de projetos\",\"descricao\":\"Registro manual\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long real=novo.get("id").asLong();
        var antes=jdbc.queryForMap("select * from chamado where id=?",real);
        var referencias=flyway.info().applied().length;
        var resultado=renovar();assertEquals(24,resultado.get("renovados").asInt());assertEquals(0,resultado.get("ignorados").asInt());
        assertEquals(antes,jdbc.queryForMap("select * from chamado where id=?",real));
        assertEquals(historicos+1,jdbc.queryForObject("select count(*) from historico",Long.class));
        var agora=LocalDateTime.now(clock).withNano(0);
        var criticos=em.createQuery("select c from ChamadoEntity c where c.prioridade='CRITICA'",
            br.com.chamadoti.infrastructure.persistence.entity.ChamadoEntity.class).getResultList();
        long risco=0,violado=0;
        for(var c:criticos){
            var situacao=br.com.chamadoti.domain.sla.CalculadoraSla.avaliar(c.abertoEm,c.limiteResolucao,null,agora).situacao();
            if(situacao==br.com.chamadoti.domain.sla.CalculadoraSla.Situacao.PROXIMO_VENCER)risco++;
            if(situacao==br.com.chamadoti.domain.sla.CalculadoraSla.Situacao.VIOLADO)violado++;
        }
        assertEquals(2,risco);assertEquals(1,violado);
        var painel=json.readTree(mvc.perform(get("/api/indicadores").param("periodo","TODOS"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2355.0/14,painel.at("/kpis/mttrMinutos").asDouble(),0.001);
        assertEquals(129.0/21,painel.at("/kpis/frtMinutos").asDouble(),0.001);
        var primeira=jdbc.queryForObject("select aberto_em from chamado where titulo='Servidor de arquivos sem acesso'",LocalDateTime.class);
        assertEquals(24,renovar().get("renovados").asInt());
        assertEquals(primeira,jdbc.queryForObject("select aberto_em from chamado where titulo='Servidor de arquivos sem acesso'",LocalDateTime.class));
        clock.instante=clock.instante.plus(Duration.ofDays(2));
        assertEquals(24,renovar().get("renovados").asInt());
        assertEquals(primeira.plusDays(2),jdbc.queryForObject("select aberto_em from chamado where titulo='Servidor de arquivos sem acesso'",LocalDateTime.class));
        assertEquals(referencias,flyway.info().applied().length);
        assertEquals(0,flyway.migrate().migrationsExecuted);
    }
    @Test void preservaCenarioComNovaInteracaoSemMudancaDeVersao()throws Exception {
        long id=jdbc.queryForObject("select id from chamado where titulo='Acesso ao sistema acadêmico bloqueado'",Long.class);
        var antes=jdbc.queryForMap("select * from chamado where id=?",id);
        mvc.perform(post("/api/chamados/"+id+"/comentarios").contentType("application/json")
            .content("{\"conteudo\":\"Interação feita na apresentação\"}")).andExpect(status().isCreated());
        long outro=jdbc.queryForObject("select id from chamado where titulo='Servidor de arquivos sem acesso'",Long.class);
        mvc.perform(put("/api/chamados/"+outro+"/prioridade").contentType("application/json")
            .content("{\"prioridade\":\"ALTA\",\"justificativa\":\"Impacto revisado na apresentação\"}")).andExpect(status().isOk());
        var editado=jdbc.queryForMap("select * from chamado where id=?",outro);
        var resultado=renovar();assertEquals(22,resultado.get("renovados").asInt());assertEquals(2,resultado.get("ignorados").asInt());
        assertEquals(antes,jdbc.queryForMap("select * from chamado where id=?",id));
        assertEquals(editado,jdbc.queryForMap("select * from chamado where id=?",outro));
    }
    @Test void exigeAdministradorAutenticado()throws Exception {
        mvc.perform(post(ENDPOINT).with(user("tecnico@chamadoti.local").roles("TECNICO"))).andExpect(status().isForbidden());
        mvc.perform(post(ENDPOINT).with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))).andExpect(status().isForbidden());
        mvc.perform(post(ENDPOINT).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
            .andExpect(status().isUnauthorized());
    }
}
