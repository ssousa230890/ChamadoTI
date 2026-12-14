package br.com.chamadoti.domain.sla;

import java.time.*;

public final class CalculadoraSla {
    private CalculadoraSla() {}
    public enum Situacao { NO_PRAZO, PROXIMO_VENCER, VIOLADO }
    public record Indicador(Situacao situacao,LocalDateTime prazo,LocalDateTime concluidoEm) {}
    public static Indicador avaliar(LocalDateTime inicio,LocalDateTime prazo,LocalDateTime conclusao,LocalDateTime agora) {
        if(conclusao!=null)return new Indicador(conclusao.isAfter(prazo)?Situacao.VIOLADO:Situacao.NO_PRAZO,prazo,conclusao);
        if(!agora.isBefore(prazo))return new Indicador(Situacao.VIOLADO,prazo,null);
        var alerta=inicio.plus(Duration.between(inicio,prazo).multipliedBy(4).dividedBy(5));
        return new Indicador(agora.isBefore(alerta)?Situacao.NO_PRAZO:Situacao.PROXIMO_VENCER,prazo,null);
    }
}
