package br.com.chamadoti.domain.chamado;

import br.com.chamadoti.domain.exception.RegraNegocioException;

public record Tecnico(String nome, String especialidade, Long usuarioId) {
    public Tecnico(String nome, String especialidade) { this(nome, especialidade, null); }
    public Tecnico {
        if (usuarioId != null && usuarioId <= 0) throw new RegraNegocioException("Identificador de técnico inválido.");
        if (nome == null || nome.isBlank() || especialidade == null || especialidade.isBlank()) {
            throw new RegraNegocioException("Nome e especialidade do técnico são obrigatórios.");
        }
        nome = nome.strip();
        especialidade = especialidade.strip();
    }
}
