package br.com.chamadoti.interfaces.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.chamadoti.domain.chamado.Prioridade;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import br.com.chamadoti.domain.chamado.Solicitante;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import br.com.chamadoti.domain.repository.ChamadoRepository;
import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.application.service.ChamadoService;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = AplicacaoWeb.class)
@AutoConfigureMockMvc
@org.springframework.test.context.ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="admin@chamadoti.local",roles="ADMIN")
class ChamadoWebTest {
    static final Path arquivo;
    static { try { arquivo = Files.createTempDirectory("chamadoti-web-").resolve("dados.tsv"); }
        catch (Exception e) { throw new ExceptionInInitializerError(e); } }
    @DynamicPropertySource static void propriedades(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:h2:mem:webtest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ChamadoService service;
    @Autowired ChamadoRepository repository;

    @Test void cicloCompletoComAcentosEPersistencia() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Como podemos ajudar?")));
        var resposta = mvc.perform(post("/api/chamados").contentType("application/json").content("""
            {"titulo":"Conexão indisponível","descricao":"Descrição com ação e solução", "nome":"José", "email":"jose@example.com", "prioridade":"ALTA"}
            """)).andExpect(status().isCreated()).andExpect(jsonPath("$.solicitante.nome").value("Administrador")).andReturn();
        long id = json.readTree(resposta.getResponse().getContentAsByteArray()).get("id").asLong();
        String url = "/api/chamados/" + id;
        mvc.perform(post(url+"/resolver").contentType("application/json").content("{\"resolucao\":\"Teste\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(post(url+"/status").contentType("application/json").content("{\"status\":\"EM_TRIAGEM\"}")).andExpect(status().isOk());
        mvc.perform(post(url+"/tecnico").contentType("application/json").content("{}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EM_ATENDIMENTO"));
        mvc.perform(post(url+"/resolver").contentType("application/json").content("{\"resolucao\":\"Conexão restaurada\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVIDO"));
        mvc.perform(post(url+"/cancelar")).andExpect(status().isUnprocessableEntity());
        assertEquals("Conexão restaurada", repository.buscarPorId(id).orElseThrow().resolucao());
        mvc.perform(get("/api/chamados").param("status","RESOLVIDO")).andExpect(status().isOk());
    }

    @Test void entradasInvalidasENaoEncontrado() throws Exception {
        mvc.perform(get("/api/chamados/999999")).andExpect(status().isNotFound());
        mvc.perform(post("/api/chamados").contentType("application/json").content("{}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/chamados").param("status","INVALIDO")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/chamados").contentType("application/json").content("{quebrado")).andExpect(status().isBadRequest());
    }

    @Test void criacoesConcorrentesNaoPerdemDados() throws Exception {
        int antes = service.listar().size();
        try (java.util.concurrent.ExecutorService pool = new org.springframework.security.concurrent.DelegatingSecurityContextExecutorService(Executors.newFixedThreadPool(4))) {
            var tarefas = IntStream.range(0, 12).<Callable<Long>>mapToObj(i -> () -> service.abrir("Teste " + i,
                "Concorrência", new Solicitante("Ana", "ana@example.com"), Prioridade.BAIXA).id()).toList();
            var ids = new HashSet<Long>();
            for(var futuro : pool.invokeAll(tarefas)) assertTrue(ids.add(futuro.get()));
            assertEquals(antes + 12, service.listar().size());
        }
    }
}
