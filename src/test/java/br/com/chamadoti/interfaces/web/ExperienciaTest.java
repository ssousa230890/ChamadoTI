package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.config.AplicacaoWeb;
import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties="spring.datasource.url=jdbc:h2:mem:experiencia;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc @ActiveProfiles("test")
class ExperienciaTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired JdbcTemplate jdbc;
    @BeforeEach void limpar(){jdbc.update("DELETE FROM historico");jdbc.update("DELETE FROM chamado");jdbc.update("DELETE FROM artigo");}
    private ResultActions admin(MockHttpServletRequestBuilder req)throws Exception{return mvc.perform(req.with(user("admin@chamadoti.local").roles("ADMIN")));}
    private ResultActions solicitante(MockHttpServletRequestBuilder req)throws Exception{return mvc.perform(req.with(user("solicitante@chamadoti.local").roles("SOLICITANTE")));}
    private MockHttpServletRequestBuilder dados(MockHttpServletRequestBuilder req,Object corpo)throws Exception{return req.contentType("application/json").content(json.writeValueAsString(corpo));}
    private long chamado(String titulo,int categoria,boolean dono)throws Exception{
        var req=dados(post("/api/chamados"),java.util.Map.of("titulo",titulo,"descricao","Descrição de conexão","categoriaId",categoria));
        var resultado=(dono?solicitante(req):admin(req)).andExpect(status().isCreated()).andReturn();return json.readTree(resultado.getResponse().getContentAsString()).get("id").asLong();
    }
    private long artigo(String titulo,int categoria,boolean publicado)throws Exception{
        return json.readTree(admin(dados(post("/api/artigos"),java.util.Map.of("titulo",titulo,"categoriaId",categoria,"conteudo","Orientação de conexão segura","publicado",publicado))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
    }
    @Test void buscaUnificadaRespeitaPropriedadeENaoRevelaRascunhos()throws Exception{
        long meu=chamado("Sinal de conexão",1,true);chamado("Sinal reservado",1,false);artigo("Sinal publicado",1,true);artigo("Sinal rascunho",1,false);
        solicitante(get("/api/busca").param("texto","Sinal")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("reservado"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("rascunho"))));
        admin(get("/api/busca").param("texto","Sinal")).andExpect(jsonPath("$.length()").value(3));
        admin(get("/api/busca").param("texto","Solicitante Demo")).andExpect(jsonPath("$[0].id").value(meu));
        admin(get("/api/busca").param("texto","%_")).andExpect(jsonPath("$.length()").value(0));
    }
    @Test void sugestoesLimitadasAPublicadosECategoriaRelacionada()throws Exception{
        artigo("Rascunho",1,false);for(int i=0;i<5;i++)artigo("Orientação "+i,1,true);artigo("Outra categoria",2,true);
        solicitante(get("/api/artigos/sugestoes").param("categoriaId","1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Rascunho"))));
        solicitante(get("/api/artigos/sugestoes").param("categoriaId","9999").param("texto","inexistentezz"))
                .andExpect(jsonPath("$.length()").value(0));
        solicitante(get("/api/artigos/sugestoes").param("texto","conexão")).andExpect(jsonPath("$.length()").value(3));
    }
    @Test void csvTemBomEscapaFormulasEAplicaFiltrosEEscopo()throws Exception{
        chamado("=HYPERLINK(\"x\")",1,true);chamado("Não exportar",1,false);
        byte[] bytes=solicitante(get("/api/chamados/exportar")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",org.hamcrest.Matchers.containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(new byte[]{(byte)0xef,(byte)0xbb,(byte)0xbf},java.util.Arrays.copyOf(bytes,3));
        String csv=new String(bytes,StandardCharsets.UTF_8);assertTrue(csv.contains("'=HYPERLINK"));assertTrue(csv.contains("\"\"x\"\""));assertFalse(csv.contains("Não exportar"));
        admin(get("/api/chamados/exportar").param("categoriaId","2")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("HYPERLINK"))));
    }
    @Test void painelFiltraCategoriaETecnicoEPreservaAmostras()throws Exception{
        long id=chamado("Painel",1,true);chamado("Fora da categoria",2,true);
        admin(dados(post("/api/chamados/"+id+"/status"),java.util.Map.of("status","EM_TRIAGEM"))).andExpect(status().isOk());
        admin(dados(post("/api/chamados/"+id+"/tecnico"),java.util.Map.of("tecnicoId",2))).andExpect(status().isOk());
        admin(dados(post("/api/chamados/"+id+"/resolver"),java.util.Map.of("resolucao","Conexão restabelecida"))).andExpect(status().isOk());
        admin(get("/api/dashboard/executivo").param("categoriaId","1").param("tecnicoId","2").param("todos","true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resumo.total").value(1))
                .andExpect(jsonPath("$.porPrioridade[0].percentual").value(100.0))
                .andExpect(jsonPath("$.porCategoria[0].avaliados").value(2))
                .andExpect(jsonPath("$.variacaoVolumePercentual").isEmpty());
        admin(get("/api/dashboard/executivo").param("tecnicoId","99999")).andExpect(jsonPath("$.resumo.total").value(0)).andExpect(jsonPath("$.resumo.mttrMinutos").isEmpty());
    }
    @Test void validacaoEAutorizacaoContinuamProblemDetail()throws Exception{
        mvc.perform(get("/api/busca").param("texto","rede")).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        admin(get("/api/busca").param("texto","a")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        solicitante(get("/api/dashboard/executivo")).andExpect(status().isForbidden());
        admin(get("/api/chamados/exportar").param("status","INVALIDO")).andExpect(status().isBadRequest());
    }
}
