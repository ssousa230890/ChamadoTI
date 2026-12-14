package br.com.chamadoti.domain;
import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.exception.RegraNegocioException;
import br.com.chamadoti.domain.sla.CalculadoraSla;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ItsmDomainTest {
    @Test void verificaTodasAsTransicoes(){
        var validas=Set.of("ABERTO:EM_TRIAGEM","ABERTO:CANCELADO","EM_TRIAGEM:EM_ATENDIMENTO","EM_TRIAGEM:CANCELADO",
                "EM_ATENDIMENTO:AGUARDANDO_USUARIO","EM_ATENDIMENTO:RESOLVIDO","EM_ATENDIMENTO:CANCELADO",
                "AGUARDANDO_USUARIO:EM_ATENDIMENTO","AGUARDANDO_USUARIO:CANCELADO","RESOLVIDO:FECHADO");
        for(var origem:StatusChamado.values())for(var destino:StatusChamado.values()){
            if(validas.contains(origem+":"+destino))assertDoesNotThrow(()->CicloVidaChamado.validar(origem,destino,true,"Solução"));
            else assertThrows(RegraNegocioException.class,()->CicloVidaChamado.validar(origem,destino,true,"Solução"));
        }
    }
    @Test void exigeTecnicoESolucao(){
        assertThrows(RegraNegocioException.class,()->CicloVidaChamado.validar(StatusChamado.EM_TRIAGEM,StatusChamado.EM_ATENDIMENTO,false,null));
        assertThrows(RegraNegocioException.class,()->CicloVidaChamado.validar(StatusChamado.EM_ATENDIMENTO,StatusChamado.RESOLVIDO,true," "));
        assertThrows(RegraNegocioException.class,()->CicloVidaChamado.validar(StatusChamado.RESOLVIDO,StatusChamado.FECHADO,true,null));
    }
    @Test void calculaPrioridadePorImpactoEUrgencia(){
        assertEquals(Prioridade.BAIXA,CicloVidaChamado.prioridade(Impacto.BAIXO,Urgencia.BAIXA));
        assertEquals(Prioridade.MEDIA,CicloVidaChamado.prioridade(Impacto.MEDIO,Urgencia.MEDIA));
        assertEquals(Prioridade.ALTA,CicloVidaChamado.prioridade(Impacto.ALTO,Urgencia.MEDIA));
        assertEquals(Prioridade.CRITICA,CicloVidaChamado.prioridade(Impacto.ALTO,Urgencia.ALTA));
    }
    @Test void slaRespeitaAlertaVencimentoEConclusao(){
        var inicio=LocalDateTime.of(2026,12,8,9,0);var prazo=inicio.plusHours(10);
        assertEquals(CalculadoraSla.Situacao.NO_PRAZO,CalculadoraSla.avaliar(inicio,prazo,null,inicio.plusHours(7)).situacao());
        assertEquals(CalculadoraSla.Situacao.PROXIMO_VENCER,CalculadoraSla.avaliar(inicio,prazo,null,inicio.plusHours(8)).situacao());
        assertEquals(CalculadoraSla.Situacao.VIOLADO,CalculadoraSla.avaliar(inicio,prazo,null,prazo).situacao());
        assertEquals(CalculadoraSla.Situacao.NO_PRAZO,CalculadoraSla.avaliar(inicio,prazo,prazo,prazo.plusDays(3)).situacao());
        assertEquals(CalculadoraSla.Situacao.VIOLADO,CalculadoraSla.avaliar(inicio,prazo,prazo.plusSeconds(1),prazo.plusDays(3)).situacao());
    }
}
