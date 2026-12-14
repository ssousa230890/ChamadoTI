package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.*;
import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.domain.chamado.*;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties="spring.datasource.url=jdbc:h2:mem:itsmtest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc @ActiveProfiles("test") @Import(ItsmTest.Tempo.class)
@WithMockUser(username="admin@chamadoti.local",roles="ADMIN")
class ItsmTest {
    static class Relogio extends Clock {
        Instant instante=Instant.parse("2026-12-08T12:00:00Z");
        public ZoneId getZone(){return ZoneId.of("America/Sao_Paulo");}
        public Clock withZone(ZoneId z){return Clock.fixed(instante,z);}
        public Instant instant(){return instante;}
        void avancar(Duration d){instante=instante.plus(d);}
    }
    @TestConfiguration static class Tempo { @Bean @Primary Relogio relogio(){return new Relogio();} }
    @Autowired Relogio relogio;@Autowired MockMvc mvc;@Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;@Autowired ChamadoService chamados;@Autowired CatalogoService catalogo;@Autowired DashboardService dashboard;
    @BeforeEach void preparar(){jdbc.update("DELETE FROM historico");jdbc.update("DELETE FROM chamado");jdbc.update("DELETE FROM artigo");relogio.instante=Instant.parse("2026-12-08T12:00:00Z");}

    @Test void fluxoCompletoHistoricoNotasESolucaoComArtigo() throws Exception {
        var r=mvc.perform(post("/api/chamados").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
                .contentType("application/json").content("{\"titulo\":\"Rede\",\"descricao\":\"Conexão falha\",\"impacto\":\"ALTO\",\"urgencia\":\"ALTA\",\"tipo\":\"INCIDENTE\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.prioridade").value("CRITICA")).andReturn();
        long id=corpo(r).get("id").asLong();String url="/api/chamados/"+id;
        mvc.perform(post(url+"/tecnico").contentType("application/json").content("{}")).andExpect(status().isUnprocessableEntity());
        triagem(id);atribuir(id);
        mvc.perform(get(url)).andExpect(jsonPath("$.slaPrimeiraResposta.concluidoEm").isEmpty());
        mvc.perform(post(url+"/comentarios").contentType("application/json").content("{\"conteudo\":\"Segredo interno\",\"interno\":true}")).andExpect(status().isCreated());
        mvc.perform(get(url)).andExpect(jsonPath("$.slaPrimeiraResposta.concluidoEm").isEmpty());
        relogio.avancar(Duration.ofMinutes(5));
        mvc.perform(post(url+"/comentarios").contentType("application/json").content("{\"conteudo\":\"Iniciamos a análise\",\"interno\":false}")).andExpect(status().isCreated());
        mvc.perform(post(url+"/status").contentType("application/json").content("{\"status\":\"AGUARDANDO_USUARIO\"}")).andExpect(status().isOk());
        mvc.perform(post(url+"/comentarios").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
                .contentType("application/json").content("{\"conteudo\":\"Já testei\"}")).andExpect(status().isCreated());
        mvc.perform(get(url)).andExpect(jsonPath("$.status").value("EM_ATENDIMENTO"));
        mvc.perform(get(url+"/historico").with(user("solicitante@chamadoti.local").roles("SOLICITANTE")))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Segredo interno"))));
        mvc.perform(post(url+"/comentarios").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
                .contentType("application/json").content("{\"conteudo\":\"Tentar nota\",\"interno\":true}")).andExpect(status().isForbidden());
        var a=mvc.perform(post("/api/artigos").contentType("application/json").content("{\"categoriaId\":1,\"titulo\":\"Solução de rede\",\"conteudo\":\"Reconfigure a conexão\",\"publicado\":true}"))
                .andExpect(status().isCreated()).andReturn();long artigo=corpo(a).get("id").asLong();
        mvc.perform(post(url+"/resolver").contentType("application/json").content("{\"resolucao\":\"Conexão restaurada\",\"artigoId\":"+artigo+"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.artigoSolucaoId").value(artigo));
        mvc.perform(post(url+"/status").with(user("tecnico@chamadoti.local").roles("TECNICO"))
                .contentType("application/json").content("{\"status\":\"FECHADO\"}")).andExpect(status().isForbidden());
        mvc.perform(post(url+"/status").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
                .contentType("application/json").content("{\"status\":\"FECHADO\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FECHADO"));
        mvc.perform(post(url+"/status").contentType("application/json").content("{\"status\":\"EM_ATENDIMENTO\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(delete("/api/artigos/"+artigo)).andExpect(status().isUnprocessableEntity());
    }

    @Test void slaCongelaPrazosEReclassificacaoNaoReiniciaRelogio() throws Exception {
        var c=abrir("SLA",Prioridade.ALTA);var prazo=c.slaResolucao().prazo();
        catalogo.configurar(1,new ItsmDto.SlaEntrada(Prioridade.ALTA,60,600));
        assertEquals(prazo,chamados.buscar(c.id()).slaResolucao().prazo());
        relogio.avancar(Duration.ofHours(9));
        var mod=chamados.reclassificar(c.id(),new ItsmDto.Reclassificacao(Prioridade.CRITICA,"Impacto ampliado"));
        assertEquals(c.abertura().plusHours(4),mod.slaResolucao().prazo());
        assertEquals("VIOLADO",mod.slaResolucao().situacao().name());
        assertTrue(chamados.historico(c.id(),PageRequest.of(0,20)).getContent().stream().anyMatch(h->h.tipo().equals("PRIORIDADE")));
    }

    @Test void filtrosPaginacaoEProtocolosConcorrentes() throws Exception {
        try(ExecutorService pool=new DelegatingSecurityContextExecutorService(Executors.newFixedThreadPool(4))){
            var tarefas=new ArrayList<Callable<ItsmDto.Chamado>>();for(int i=0;i<8;i++)tarefas.add(()->abrir("Filtro concorrente",Prioridade.MEDIA));
            var protocolos=new HashSet<String>();for(var f:pool.invokeAll(tarefas))assertTrue(protocolos.add(f.get().protocolo()));
        }
        mvc.perform(get("/api/chamados").param("texto","Filtro").param("prioridade","MEDIA").param("categoriaId","1").param("size","3"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(8)).andExpect(jsonPath("$.content.length()").value(3));
        admin();var req=chamados.abrir(new ItsmDto.Abertura("Requisição","Instalar aplicativo",TipoChamado.REQUISICAO_SERVICO,1L,Impacto.BAIXO,Urgencia.BAIXA,null,null,null));
        assertTrue(req.protocolo().startsWith("REQ-2026-"));
        mvc.perform(get("/api/chamados").param("protocolo",req.protocolo())).andExpect(jsonPath("$.totalElements").value(1));
        triagem(req.id());atribuir(req.id());
        mvc.perform(get("/api/chamados").param("tecnicoId","1")).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test void atribuicoesConcorrentesGeramUmaUnicaMudanca() throws Exception {
        var c=abrir("Assumir simultaneamente",Prioridade.MEDIA);triagem(c.id());
        try(ExecutorService pool=new DelegatingSecurityContextExecutorService(Executors.newFixedThreadPool(2))){
            Callable<Boolean> assumir=()->{try{chamados.atribuir(c.id(),null);return true;}catch(br.com.chamadoti.domain.exception.RegraNegocioException e){return false;}};
            int sucesso=0;for(var futuro:pool.invokeAll(List.of(assumir,assumir)))if(futuro.get())sucesso++;
            assertEquals(1,sucesso);
        }
        assertEquals(1,chamados.historico(c.id(),PageRequest.of(0,20)).stream().filter(h->h.tipo().equals("ATRIBUICAO")).count());
    }

    @Test void dashboardCalculaMttrComplianceECancelados() throws Exception {
        var c=abrir("Métrica",Prioridade.MEDIA);triagem(c.id());atribuir(c.id());relogio.avancar(Duration.ofHours(2));chamados.resolver(c.id(),"Resolvido");
        var cancelado=abrir("Cancelar",Prioridade.CRITICA);chamados.cancelar(cancelado.id());
        var d=dashboard.calcular(c.abertura().minusMinutes(1),LocalDateTime.now(relogio).plusSeconds(1));
        assertEquals(2,d.total());assertEquals(120.0,d.mttrMinutos());assertEquals(100.0,d.cumprimentoResolucaoPercentual());assertEquals(0,d.criticos());
        jdbc.update("UPDATE chamado SET resolvido_em=NULL WHERE id=?",c.id());
        d=dashboard.calcular(c.abertura().minusMinutes(1),LocalDateTime.now(relogio).plusSeconds(1));assertEquals(1,d.resolvidosSemData());assertNull(d.mttrMinutos());
        mvc.perform(get("/api/dashboard").with(user("tecnico@chamadoti.local").roles("TECNICO"))).andExpect(status().isForbidden());
    }

    @Test void prioridadeAltaAtivaEPendentesSaoIguaisEmTodosOsContratos() throws Exception {
        var c=abrir("Alta ainda pendente",Prioridade.ALTA);
        var inicio=c.abertura().minusMinutes(1).toString();var fim=LocalDateTime.now(relogio).plusSeconds(1).toString();
        var atual=corpo(mvc.perform(get("/api/indicadores").param("inicio",inicio).param("fim",fim)).andExpect(status().isOk()).andReturn());
        var antigo=corpo(mvc.perform(get("/api/dashboard").param("inicio",inicio).param("fim",fim)).andExpect(status().isOk()).andReturn());
        assertEquals(1,atual.at("/kpis/criticos").asLong());assertEquals(1,antigo.get("criticos").asLong());
        assertEquals(0,atual.at("/kpis/slaAvaliados").asLong());assertTrue(antigo.get("slaGlobalPercentual").isNull());
        var alta=java.util.stream.StreamSupport.stream(atual.get("slaPorPrioridade").spliterator(),false)
            .filter(s->s.get("prioridade").asText().equals("ALTA")).findFirst().orElseThrow();
        assertEquals(2,alta.get("pendentes").asLong());assertEquals(0,alta.get("noPrazo").asLong());
        assertEquals(0,alta.get("avaliados").asLong());assertTrue(alta.get("percentual").isNull());
    }

    @Test void artigosRascunhosECategoriasProtegidos() throws Exception {
        var r=mvc.perform(post("/api/artigos").contentType("application/json").content("{\"categoriaId\":1,\"titulo\":\"Rascunho exclusivo\",\"conteudo\":\"Interno\",\"publicado\":false}"))
                .andExpect(status().isCreated()).andReturn();long id=corpo(r).get("id").asLong();
        mvc.perform(post("/api/artigos").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))
                .contentType("application/json").content("{\"categoriaId\":1,\"titulo\":\"Tentativa\",\"conteudo\":\"Texto\",\"publicado\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/artigos/"+id).with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/artigos").param("texto","Rascunho").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(put("/api/artigos/"+id).contentType("application/json").content("{\"categoriaId\":1,\"titulo\":\"Publicado\",\"conteudo\":\"Público\",\"publicado\":true}")).andExpect(status().isOk());
        mvc.perform(get("/api/artigos/"+id).with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))).andExpect(status().isOk());
        mvc.perform(delete("/api/artigos/"+id)).andExpect(status().isNoContent());
        mvc.perform(put("/api/categorias/1/sla").with(user("tecnico@chamadoti.local").roles("TECNICO"))
                .contentType("application/json").content("{\"prioridade\":\"ALTA\",\"primeiraRespostaMinutos\":60,\"resolucaoMinutos\":480}"))
                .andExpect(status().isForbidden());
    }
    @Test void categoriasConfiguraveisEValidacaoDeSla() throws Exception {
        var r=mvc.perform(post("/api/categorias").contentType("application/json")
                .content("{\"nome\":\"Categoria nova\",\"descricao\":\"Suporte especializado\",\"ativa\":true}"))
                .andExpect(status().isCreated()).andReturn();long id=corpo(r).get("id").asLong();
        mvc.perform(get("/api/categorias/"+id+"/sla")).andExpect(jsonPath("$.length()").value(4));
        mvc.perform(put("/api/categorias/"+id+"/sla").contentType("application/json")
                .content("{\"prioridade\":\"CRITICA\",\"primeiraRespostaMinutos\":60,\"resolucaoMinutos\":15}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/categorias/"+id).contentType("application/json")
                .content("{\"nome\":\"Categoria nova\",\"descricao\":\"Desativada\",\"ativa\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/chamados").contentType("application/json")
                .content("{\"titulo\":\"Teste\",\"descricao\":\"Teste\",\"categoriaId\":"+id+"}"))
                .andExpect(status().isUnprocessableEntity());
    }
    private ItsmDto.Chamado abrir(String titulo,Prioridade p){admin();return chamados.abrir(titulo,"Descrição de teste",null,p);}
    private JsonNode corpo(MvcResult r)throws Exception{return json.readTree(r.getResponse().getContentAsByteArray());}
    private void triagem(long id)throws Exception{mvc.perform(post("/api/chamados/"+id+"/status").contentType("application/json").content("{\"status\":\"EM_TRIAGEM\"}")).andExpect(status().isOk());admin();}
    private void atribuir(long id)throws Exception{mvc.perform(post("/api/chamados/"+id+"/tecnico").contentType("application/json").content("{}")).andExpect(status().isOk());admin();}
    private void admin(){var c=org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();c.setAuthentication(org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("admin@chamadoti.local",null,List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))));org.springframework.security.core.context.SecurityContextHolder.setContext(c);}
}
