package br.com.chamadoti.domain.sla;

import br.com.chamadoti.domain.chamado.*;
import java.time.*;
import java.util.DoubleSummaryStatistics;

/** Definições formais compartilhadas por todos os contratos analíticos. */
public final class MetricasAtendimento {
    private MetricasAtendimento() {}
    public enum EstadoMeta { CUMPRIDA, VIOLADA, PENDENTE, EM_RISCO, NAO_APLICAVEL }
    public record Meta(EstadoMeta estado) {
        public boolean avaliada() { return cumprida() || violada(); }
        public boolean cumprida() { return estado == EstadoMeta.CUMPRIDA; }
        public boolean violada() { return estado == EstadoMeta.VIOLADA; }
        public boolean pendente() { return estado == EstadoMeta.PENDENTE || emRisco(); }
        public boolean emRisco() { return estado == EstadoMeta.EM_RISCO; }
    }
    public static Meta avaliar(StatusChamado status, LocalDateTime abertura, LocalDateTime prazo,
            LocalDateTime conclusao, LocalDateTime agora) {
        if (status == StatusChamado.CANCELADO) return new Meta(EstadoMeta.NAO_APLICAVEL);
        if (conclusao != null) return new Meta(conclusao.isAfter(prazo) ? EstadoMeta.VIOLADA : EstadoMeta.CUMPRIDA);
        // Registros encerrados sem data não permitem inferir cumprimento ou atraso.
        if (CicloVidaChamado.encerrado(status)) return new Meta(EstadoMeta.NAO_APLICAVEL);
        return new Meta(switch (CalculadoraSla.avaliar(abertura, prazo, null, agora).situacao()) {
            case VIOLADO -> EstadoMeta.VIOLADA;
            case PROXIMO_VENCER -> EstadoMeta.EM_RISCO;
            case NO_PRAZO -> EstadoMeta.PENDENTE;
        });
    }
    public static boolean critico(StatusChamado status, Prioridade prioridade) {
        return !CicloVidaChamado.encerrado(status) && (prioridade == Prioridade.ALTA || prioridade == Prioridade.CRITICA);
    }
    public static boolean contem(LocalDateTime inicio, LocalDateTime fim, LocalDateTime evento) {
        return evento != null && !evento.isBefore(inicio) && evento.isBefore(fim);
    }
    /** MTTR usa resolução; FRT usa primeiro atendimento. Ambos usam a janela do evento. */
    public static void acumularTempo(DoubleSummaryStatistics amostra, StatusChamado status,
            LocalDateTime abertura, LocalDateTime evento, LocalDateTime inicio, LocalDateTime fim) {
        if (status != StatusChamado.CANCELADO && contem(inicio, fim, evento)) amostra.accept(minutos(abertura, evento));
    }
    public static double minutos(LocalDateTime inicio, LocalDateTime fim) { return Duration.between(inicio, fim).toMillis() / 60000.0; }
    public static Double media(DoubleSummaryStatistics s) { return s.getCount() == 0 ? null : s.getAverage(); }
    public static Double percentual(long cumpridos, long avaliados) { return avaliados == 0 ? null : 100.0 * cumpridos / avaliados; }
}
