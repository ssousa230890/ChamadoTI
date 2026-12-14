package br.com.chamadoti.application.dto;

import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.sla.CalculadoraSla;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.Map;

public final class ItsmDto {
    private ItsmDto() {}
    public record Abertura(@NotBlank @Size(max=160) String titulo,@NotBlank @Size(max=10000) String descricao,
            TipoChamado tipo,Long categoriaId,Impacto impacto,Urgencia urgencia,Prioridade prioridade,
            @Size(max=160) String nome,@Size(max=254) String email) {
        public Abertura { if(tipo==null)tipo=TipoChamado.INCIDENTE;if(impacto==null)impacto=Impacto.MEDIO;if(urgencia==null)urgencia=Urgencia.MEDIA; }
    }
    public record Chamado(Long id,String protocolo,String titulo,String descricao,Usuario solicitante,Usuario tecnico,
            Categoria categoria,TipoChamado tipo,Impacto impacto,Urgencia urgencia,Prioridade prioridade,StatusChamado status,
            LocalDateTime abertura,String resolucao,Long artigoSolucaoId,LocalDateTime resolvidoEm,LocalDateTime fechadoEm,
            CalculadoraSla.Indicador slaPrimeiraResposta,CalculadoraSla.Indicador slaResolucao,boolean slaAplicavel,Long versao) {}
    public record Usuario(Long id,String nome,String email,String especialidade) {
        @com.fasterxml.jackson.annotation.JsonProperty("usuarioId") public Long usuarioId() { return id; }
    }
    public record Categoria(Long id,String nome,String descricao,boolean ativa) {}
    public record Filtro(String protocolo,String texto,StatusChamado status,Prioridade prioridade,Long categoriaId,Long tecnicoId) {
        public static Filtro vazio() { return new Filtro(null,null,null,null,null,null); }
    }
    public record Transicao(@NotNull StatusChamado status,@Size(max=10000) String solucao,Long artigoId) {}
    public record Resolucao(@NotBlank @Size(max=10000) String resolucao,Long artigoId) {}
    public record Atribuicao(Long tecnicoId) {}
    public record Reclassificacao(@NotNull Prioridade prioridade,@NotBlank @Size(max=1000) String justificativa) {}
    public record Comentario(@NotBlank @Size(max=10000) String conteudo,boolean interno) {}
    public record Historico(Long id,Long chamadoId,String autor,String tipo,String visibilidade,String conteudo,
            String valorAnterior,String valorNovo,LocalDateTime criadoEm) {}
    public record CategoriaEntrada(@NotBlank @Size(max=120) String nome,@NotBlank @Size(max=500) String descricao,boolean ativa) {}
    public record SlaEntrada(@NotNull Prioridade prioridade,@Min(1) @Max(525600) int primeiraRespostaMinutos,
            @Min(1) @Max(5256000) int resolucaoMinutos) {}
    public record RegraSla(Long id,Long categoriaId,Prioridade prioridade,int primeiraRespostaMinutos,int resolucaoMinutos) {}
    public record ArtigoEntrada(@NotNull @Positive Long categoriaId,@NotBlank @Size(max=200) String titulo,
            @NotBlank @Size(max=50000) String conteudo,boolean publicado) {}
    public record Artigo(Long id,Long categoriaId,String titulo,String conteudo,boolean publicado,Long autorId,LocalDateTime atualizadoEm) {}
    public record Dashboard(LocalDateTime inicio,LocalDateTime fim,long total,Map<StatusChamado,Long> porStatus,long criticos,
            long resolvidosComData,long resolvidosSemData,Double mttrMinutos,long respostasAvaliadas,Double cumprimentoPrimeiraRespostaPercentual,
            long resolucoesAvaliadas,Double cumprimentoResolucaoPercentual,long abertosComSlaViolado,long slaAvaliados,long slaCumpridos,Double slaGlobalPercentual,Double frtMinutos,long frtAvaliados,String metodologia) {}
}
