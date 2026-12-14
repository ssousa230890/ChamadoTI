package br.com.chamadoti.application.dto;

import java.time.LocalDate;
import java.util.List;

public final class ExperienciaDto {
    private ExperienciaDto() {}
    public record Resultado(String tipo,Long id,String referencia,String titulo,String contexto) {}
    public record Sugestao(Long id,String titulo,String resumo) {}
    public record Ponto(LocalDate data,long aberturas,long resolucoes) {}
    public record Desempenho(String grupo,long avaliados,long cumpridos,Double percentual) {}
    public record Painel(ItsmDto.Dashboard resumo,List<Ponto> evolucao,List<Desempenho> porPrioridade,
            List<Desempenho> porCategoria,Double variacaoVolumePercentual,long proximosVencimento,String agrupamento) {}
}
