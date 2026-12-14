package br.com.chamadoti.domain.chamado;

import br.com.chamadoti.domain.chamado.Prioridade;
import br.com.chamadoti.domain.chamado.StatusChamado;
import br.com.chamadoti.domain.exception.RegraNegocioException;
import java.time.LocalDateTime;

/** Agregado imutável: toda transição produz uma nova versão validada. */
public record Chamado(long id, String titulo, String descricao, Solicitante solicitante,
                      Prioridade prioridade, StatusChamado status, Tecnico tecnico,
                      LocalDateTime abertura, String resolucao) {
    public Chamado {
        if (id <= 0 || titulo == null || titulo.isBlank() || descricao == null || descricao.isBlank()
                || solicitante == null || prioridade == null || status == null || abertura == null) {
            throw new RegraNegocioException("Dados obrigatórios do chamado inválidos.");
        }
        if ((status == StatusChamado.EM_ATENDIMENTO || status == StatusChamado.AGUARDANDO_USUARIO || status == StatusChamado.RESOLVIDO || status == StatusChamado.FECHADO)
                && tecnico == null) {
            throw new RegraNegocioException("Chamado em atendimento ou resolvido exige técnico.");
        }
        if (status == StatusChamado.ABERTO && tecnico != null) {
            throw new RegraNegocioException("Chamado aberto não pode ter técnico atribuído.");
        }
        if ((status == StatusChamado.RESOLVIDO || status == StatusChamado.FECHADO) && (resolucao == null || resolucao.isBlank())) {
            throw new RegraNegocioException("Informe a resolução do chamado.");
        }
        if (status != StatusChamado.RESOLVIDO && status != StatusChamado.FECHADO && resolucao != null) {
            throw new RegraNegocioException("Somente chamados resolvidos podem ter resolução.");
        }
        titulo = titulo.strip();
        descricao = descricao.strip();
        if (resolucao != null) resolucao = resolucao.strip();
    }

    public Chamado atribuir(Tecnico responsavel) {
        if (status != StatusChamado.EM_TRIAGEM || responsavel == null) {
            throw new RegraNegocioException("Somente chamados em triagem podem receber um técnico válido.");
        }
        return new Chamado(id, titulo, descricao, solicitante, prioridade,
                StatusChamado.EM_ATENDIMENTO, responsavel, abertura, null);
    }

    public Chamado resolver(String solucao) {
        if (status != StatusChamado.EM_ATENDIMENTO) {
            throw new RegraNegocioException("Somente chamados em atendimento podem ser resolvidos.");
        }
        return new Chamado(id, titulo, descricao, solicitante, prioridade,
                StatusChamado.RESOLVIDO, tecnico, abertura, solucao);
    }

    public Chamado transicionar(StatusChamado destino, String solucao) {
        String texto = destino == StatusChamado.RESOLVIDO ? solucao : resolucao;
        CicloVidaChamado.validar(status,destino,tecnico != null,texto);
        return new Chamado(id,titulo,descricao,solicitante,prioridade,destino,tecnico,abertura,texto);
    }
    public Chamado cancelar() { return transicionar(StatusChamado.CANCELADO,null); }
}
