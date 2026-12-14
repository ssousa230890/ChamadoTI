package br.com.chamadoti.domain;

import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.sla.MetricasAtendimento;
import java.time.*;
import java.util.DoubleSummaryStatistics;
import org.junit.jupiter.api.Test;
import static br.com.chamadoti.domain.sla.MetricasAtendimento.*;
import static org.junit.jupiter.api.Assertions.*;

class MetricasAtendimentoTest {
    private final LocalDateTime inicio=LocalDateTime.of(2026,12,10,8,0),prazo=inicio.plusHours(1);
    @Test void pendentesInclusiveRiscoNaoEntramNoDenominador(){
        var pendente=avaliar(StatusChamado.EM_ATENDIMENTO,inicio,prazo,null,inicio.plusMinutes(10));
        var risco=avaliar(StatusChamado.EM_ATENDIMENTO,inicio,prazo,null,inicio.plusMinutes(48));
        assertTrue(pendente.pendente());assertFalse(pendente.avaliada());
        assertTrue(risco.emRisco());assertTrue(risco.pendente());assertFalse(risco.avaliada());
        assertNull(percentual(0,0));
    }
    @Test void limiteSemConclusaoViolaMasConclusaoNoLimiteCumpre(){
        assertTrue(avaliar(StatusChamado.EM_ATENDIMENTO,inicio,prazo,null,prazo).violada());
        assertTrue(avaliar(StatusChamado.RESOLVIDO,inicio,prazo,prazo,prazo.plusHours(1)).cumprida());
        assertTrue(avaliar(StatusChamado.RESOLVIDO,inicio,prazo,prazo.plusSeconds(1),prazo.plusHours(1)).violada());
        assertEquals(75.0,percentual(3,4));
    }
    @Test void canceladosEEncerradosSemDataNaoInventamMetas(){
        assertEquals(EstadoMeta.NAO_APLICAVEL,avaliar(StatusChamado.CANCELADO,inicio,prazo,prazo,prazo).estado());
        assertEquals(EstadoMeta.NAO_APLICAVEL,avaliar(StatusChamado.FECHADO,inicio,prazo,null,prazo.plusDays(2)).estado());
        assertTrue(critico(StatusChamado.ABERTO,Prioridade.ALTA));
        assertTrue(critico(StatusChamado.EM_ATENDIMENTO,Prioridade.CRITICA));
        assertFalse(critico(StatusChamado.RESOLVIDO,Prioridade.CRITICA));
    }
    @Test void temposRespeitamJanelaDoEventoECancelamento(){
        var amostra=new DoubleSummaryStatistics();
        // Abertura anterior ao intervalo ainda participa quando o evento está nele.
        MetricasAtendimento.acumularTempo(amostra,StatusChamado.RESOLVIDO,inicio.minusHours(2),inicio,inicio,prazo);
        acumularTempo(amostra,StatusChamado.RESOLVIDO,inicio,prazo,inicio,prazo); // fim exclusivo
        acumularTempo(amostra,StatusChamado.CANCELADO,inicio,inicio.plusMinutes(5),inicio,prazo);
        assertEquals(1,amostra.getCount());assertEquals(120.0,media(amostra));
        assertNull(media(new DoubleSummaryStatistics()));
    }
}
