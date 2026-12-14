package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.config.AplicacaoWeb;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.flywaydb.core.Flyway;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties={
    "spring.datasource.url=jdbc:h2:mem:indicadores;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.flyway.locations=classpath:db/migration,classpath:db/demo,classpath:db/showcase"})
@ActiveProfiles("test") @AutoConfigureMockMvc
class IndicadoresTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired JdbcTemplate jdbc;@Autowired Flyway flyway;
    private JsonNode painel(String... parametros)throws Exception{
        var r=get("/api/indicadores").with(user("admin@chamadoti.local").roles("ADMIN"));
        for(int i=0;i<parametros.length;i+=2)r.param(parametros[i],parametros[i+1]);
        return json.readTree(mvc.perform(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    @Test void cargaCompletaTemVinteEQuatroTresTecnicosEMetricasConsistentes()throws Exception{
        var p=painel("periodo","TODOS");var k=p.get("kpis");
        assertEquals(24,k.get("total").asLong());assertEquals(9,k.get("abertos").asLong());
        assertEquals(6,k.get("emAtendimento").asLong());assertEquals(3,k.get("criticos").asLong());
        assertEquals(1,k.get("violados").asLong());assertEquals(2,k.get("proximosVencimento").asLong());
        long riscos=0;for(var s:p.get("slaPorPrioridade")){long risco=s.get("proximosVencimento").asLong();assertTrue(risco<=s.get("pendentes").asLong());riscos+=risco;if(s.get("prioridade").asText().equals("CRITICA")){assertEquals(2,risco);assertEquals(1,s.get("violados").asLong());}}
        assertEquals(2,riscos);
        assertEquals(14,k.get("resolucoesAvaliadas").asLong());
        assertEquals(36,k.get("slaAvaliados").asLong());assertEquals(33,k.get("slaCumpridos").asLong());
        assertEquals(100.0*33/36,k.get("slaGlobalPercentual").asDouble(),0.001);
        assertEquals(2355.0/14,k.get("mttrMinutos").asDouble(),0.001);
        assertEquals(129.0/21,k.get("frtMinutos").asDouble(),0.001);
        assertTrue(p.get("anterior").isNull());assertEquals(3,p.get("tecnicos").size());
        long resolvidos=0,carga=0,totalCategorias=0,totalStatus=0,totalPrioridades=0,totalMeses=0;
        long anterior=Long.MAX_VALUE;
        for(var t:p.get("tecnicos")){assertTrue(t.get("resolvidos").asLong()<=anterior);anterior=t.get("resolvidos").asLong();resolvidos+=anterior;carga+=t.get("cargaAtiva").asLong();assertFalse(t.get("iniciais").asText().isBlank());}
        assertEquals(14,resolvidos);assertEquals(6,carga);
        for(var c:p.get("categorias"))totalCategorias+=c.get("total").asLong();
        for(var s:p.get("porStatus"))totalStatus+=s.asLong();for(var s:p.get("porPrioridade"))totalPrioridades+=s.asLong();
        assertEquals(24,totalCategorias);assertEquals(24,totalStatus);assertEquals(24,totalPrioridades);
        String ultima="";for(var m:p.get("evolucaoMensal")){assertTrue(m.get("mes").asText().compareTo(ultima)>0);ultima=m.get("mes").asText();totalMeses+=m.get("abertos").asLong();}
        assertEquals(24,totalMeses);assertEquals(12,p.get("evolucaoMensal").size());
        assertEquals(24,jdbc.queryForObject("SELECT COUNT(*) FROM chamado",Integer.class));
        assertEquals(0,flyway.migrate().migrationsExecuted);
        long proximo=jdbc.queryForObject("SELECT nextval('chamado_id_seq')",Long.class);assertTrue(proximo>24);
    }
    @Test void filtrosPeriodosComparativosEAmostraVazia()throws Exception{
        for(String periodo:List.of("HOJE","7D","30D","90D","MES_ATUAL","ANO_ATUAL","TODOS")){
            var p=painel("periodo",periodo);assertEquals(periodo,p.get("periodo").asText());assertTrue(p.get("evolucaoDiaria").size()<=30);
            if(!periodo.equals("TODOS"))assertFalse(p.get("anterior").isNull());
        }
        long tec=jdbc.queryForObject("SELECT id FROM usuario WHERE email='camila@chamadoti.local'",Long.class);
        long cat=jdbc.queryForObject("SELECT id FROM categoria WHERE nome='Redes'",Long.class);
        var p=painel("periodo","TODOS","tecnicoId",String.valueOf(tec),"categoriaId",String.valueOf(cat));
        assertEquals(1,p.get("tecnicos").size());assertEquals(1,p.get("categorias").size());assertEquals("Redes",p.at("/categorias/0/nome").asText());
        var vazio=painel("categoriaId","999999");assertEquals(0,vazio.at("/kpis/total").asLong());assertTrue(vazio.at("/kpis/slaGlobalPercentual").isNull());assertTrue(vazio.at("/kpis/mttrMinutos").isNull());assertTrue(vazio.at("/kpis/frtMinutos").isNull());
        var p30=painel("periodo","30D");long total30=p30.at("/kpis/total").asLong();
        // Em meses curtos, o exemplo de um mês atrás também cabe na janela de 30 dias.
        assertTrue(total30==18||total30==19);
        if(p30.at("/anterior/total").asLong()>0)assertTrue(p30.at("/variacoes/total").isNumber());else assertTrue(p30.at("/variacoes/total").isNull());
        assertEquals(Duration.between(LocalDateTime.parse(p30.get("inicio").asText()),LocalDateTime.parse(p30.get("fim").asText())),Duration.between(LocalDateTime.parse(p30.get("inicioAnterior").asText()),LocalDateTime.parse(p30.get("fimAnterior").asText())));
        assertEquals(0,vazio.at("/variacoes/total").asDouble());
    }
    @Test @Transactional void resolucaoDeChamadoAnteriorContaNaEntregaMasNaoNaAbertura()throws Exception{
        var limites=painel("periodo","30D");
        // Move uma resolução antiga para o intervalo sem mudar a abertura.
        long id=jdbc.queryForObject("SELECT MIN(id) FROM chamado WHERE titulo='Reorganizar pontos de rede da biblioteca'",Long.class);
        var agora=LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusMinutes(1);
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>)c->{
            try(var p=c.prepareStatement("UPDATE chamado SET resolvido_em=? WHERE id=?")){
                p.setTimestamp(1,java.sql.Timestamp.valueOf(agora),Calendar.getInstance(TimeZone.getTimeZone("UTC")));p.setLong(2,id);p.executeUpdate();
            }return null;
        });
        var atualizado=painel("periodo","30D");
        assertEquals(limites.at("/kpis/total").asLong(),atualizado.at("/kpis/total").asLong());
        assertEquals(limites.at("/kpis/resolucoesAvaliadas").asLong()+1,atualizado.at("/kpis/resolucoesAvaliadas").asLong());
    }
    @Test void endpointProtegidoEValidacaoDePeriodo()throws Exception{
        mvc.perform(get("/api/indicadores")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/indicadores").with(user("tecnico@chamadoti.local").roles("TECNICO"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/indicadores").with(user("solicitante@chamadoti.local").roles("SOLICITANTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/indicadores").param("periodo","INVALIDO").with(user("admin@chamadoti.local").roles("ADMIN"))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/indicadores").param("inicio","2026-01-02T12:00:00").param("fim","2026-01-01T12:00:00").with(user("admin@chamadoti.local").roles("ADMIN"))).andExpect(status().isUnprocessableEntity());
    }
    @Test void contratosLegadosEGraficoUsamAsMesmasMetas()throws Exception{
        var ate=LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusSeconds(1).toString();
        var desde=LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusYears(2).toString();
        for(String categoria:List.of("", "1", "999999")){
            var parametros=categoria.isEmpty()?new String[]{"inicio",desde,"fim",ate}:new String[]{"inicio",desde,"fim",ate,"categoriaId",categoria};
            var p=painel(parametros);var k=p.get("kpis");
            var req=get("/api/dashboard/executivo").param("inicio",desde).param("fim",ate).with(user("admin@chamadoti.local").roles("ADMIN"));
            if(!categoria.isEmpty())req.param("categoriaId",categoria);
            var legado=json.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            var resumo=legado.get("resumo");
            for(String campo:List.of("total","criticos","mttrMinutos","frtMinutos","frtAvaliados","slaAvaliados","slaCumpridos","slaGlobalPercentual"))assertEquals(k.get(campo),resumo.get(campo),campo);
            long avaliados=0,cumpridos=0;
            for(var s:p.get("slaPorPrioridade")){
                assertEquals(s.get("noPrazo").asLong()+s.get("violados").asLong(),s.get("avaliados").asLong());
                avaliados+=s.get("avaliados").asLong();cumpridos+=s.get("noPrazo").asLong();
                if(s.get("avaliados").asLong()==0)assertTrue(s.get("percentual").isNull());
            }
            assertEquals(k.get("slaAvaliados").asLong(),avaliados);assertEquals(k.get("slaCumpridos").asLong(),cumpridos);
            var detalhes=p.get("detalhesSla");
            assertEquals(k.get("slaAvaliados").asLong(),detalhes.get("respostasAvaliadas").asLong()+detalhes.get("resolucoesAvaliadas").asLong());
            assertEquals(k.get("slaCumpridos").asLong(),detalhes.get("respostasCumpridas").asLong()+detalhes.get("resolucoesCumpridas").asLong());
            if(categoria.isEmpty()){
                var simples=json.readTree(mvc.perform(get("/api/dashboard").param("inicio",desde).param("fim",ate).with(user("admin@chamadoti.local").roles("ADMIN"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                assertEquals(resumo,simples);
            }
        }
    }
}
