package br.com.chamadoti.infrastructure;

import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.domain.sla.CalculadoraSla;
import br.com.chamadoti.infrastructure.persistence.entity.ChamadoEntity;
import jakarta.persistence.EntityManager;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.flywaydb.core.Flyway;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AplicacaoWeb.class, properties={
    "spring.datasource.url=jdbc:h2:mem:showcase;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.flyway.locations=classpath:db/migration,classpath:db/demo,classpath:db/showcase"})
@ActiveProfiles("test")
class SeedDemonstracaoTest {
    @Autowired EntityManager em;
    @Autowired Clock clock;
    @Autowired Flyway flyway;

    @Test @Transactional void cargaTemDatasCoerentesArtigosHistoricoESlaReal() {
        var agora = LocalDateTime.now(clock);
        // Verifica a carga V4 original, com o esquema atual e as cargas aditivas seguintes.
        var chamados = em.createQuery("select c from ChamadoEntity c where c.id <= 15", ChamadoEntity.class).getResultList();
        assertEquals(15, chamados.size());
        assertEquals(7, chamados.stream().map(c -> c.status).distinct().count());
        assertTrue(chamados.stream().allMatch(c -> !c.abertoEm.isBefore(agora.minusDays(15)) && !c.abertoEm.isAfter(agora)));
        assertTrue(chamados.stream().map(c -> c.abertoEm.toLocalDate()).distinct().count() >= 8);
        var criticos = chamados.stream().filter(c -> c.prioridade.name().equals("CRITICA")).toList();
        assertEquals(3, criticos.size());
        assertEquals(2, criticos.stream().filter(c -> CalculadoraSla.avaliar(c.abertoEm,c.limiteResolucao,c.resolvidoEm,agora).situacao() == CalculadoraSla.Situacao.PROXIMO_VENCER).count());
        assertEquals(1, criticos.stream().filter(c -> CalculadoraSla.avaliar(c.abertoEm,c.limiteResolucao,c.resolvidoEm,agora).situacao() == CalculadoraSla.Situacao.VIOLADO).count());
        assertTrue(criticos.stream().allMatch(c -> c.primeiraRespostaEm != null && c.primeiraRespostaEm.isBefore(c.limitePrimeiraResposta)));
        assertEquals(6, chamados.stream().filter(c -> c.resolvidoEm != null && c.artigoSolucaoId != null).count());
        assertEquals(0L, em.createQuery("select count(c) from ChamadoEntity c, ArtigoEntity a where c.artigoSolucaoId=a.id and c.categoria.id<>a.categoriaId",Long.class).getSingleResult());
        assertEquals(4L, em.createQuery("select count(a) from ArtigoEntity a where a.publicado=true",Long.class).getSingleResult());
        assertTrue(em.createQuery("select count(h) from HistoricoEntity h",Long.class).getSingleResult() >= 50);
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertEquals(24L, em.createQuery("select count(c) from ChamadoEntity c",Long.class).getSingleResult());
    }
}
