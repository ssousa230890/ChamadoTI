package br.com.chamadoti.application.dto;

import br.com.chamadoti.domain.chamado.*;
import java.time.*;
import java.util.*;

public final class IndicadoresDto {
    private IndicadoresDto() {}
    public record Metricas(long total, long abertos, long emAtendimento, long criticos,
            long slaAvaliados, long slaCumpridos, Double slaGlobalPercentual,
            long violados, long proximosVencimento, Double mttrMinutos, String mttrFormatado,
            long resolucoesAvaliadas, Double frtMinutos, String frtFormatado, long frtAvaliados) {}
    public record Dia(LocalDate data, String rotulo, long abertos, long resolvidos) {}
    public record Mes(YearMonth mes, String rotulo, long abertos, long resolvidos,
            long slaAvaliados, long slaCumpridos, Double slaPercentual) {}
    public record Categoria(long id, String nome, long total, Double percentual, long abertos, long slaAvaliados, long slaCumpridos) {}
    public record DetalhesSla(long respostasAvaliadas, long respostasCumpridas, long resolucoesAvaliadas, long resolucoesCumpridas, long resolvidosSemData) {}
    /** Contagens de metas de resposta + resolução; risco é subconjunto de pendentes. */
    public record SlaPrioridade(Prioridade prioridade, long noPrazo, long violados, long pendentes, long proximosVencimento) {
        @com.fasterxml.jackson.annotation.JsonProperty public long avaliados() { return noPrazo + violados; }
        @com.fasterxml.jackson.annotation.JsonProperty public Double percentual() {
            return br.com.chamadoti.domain.sla.MetricasAtendimento.percentual(noPrazo, avaliados());
        }
    }
    public record Tecnico(long id, String nome, String especialidade, String iniciais,
            long resolvidos, long cargaAtiva, Double mttrMinutos, String mttrFormatado,
            Double slaPercentual, long slaAvaliados) {}
    public record Painel(String periodo, LocalDateTime inicio, LocalDateTime fim,
            LocalDateTime inicioAnterior, LocalDateTime fimAnterior,
            LocalDate inicioSerieDiaria, LocalDate inicioSerieMensal,
            Metricas kpis, Metricas anterior, Map<String, Double> variacoes,
            List<Dia> evolucaoDiaria, List<Mes> evolucaoMensal, List<Categoria> categorias,
            Map<StatusChamado, Long> porStatus, Map<Prioridade, Long> porPrioridade,
            List<SlaPrioridade> slaPorPrioridade, List<Tecnico> tecnicos, DetalhesSla detalhesSla, String metodologia) {}
}
