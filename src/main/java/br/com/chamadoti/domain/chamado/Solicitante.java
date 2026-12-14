package br.com.chamadoti.domain.chamado;

import br.com.chamadoti.domain.exception.RegraNegocioException;

public record Solicitante(String nome, String email) {
    public Solicitante {
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Nome do solicitante é obrigatório.");
        }
        if (email == null || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new RegraNegocioException("E-mail do solicitante inválido.");
        }
        nome = nome.strip();
        email = email.strip();
    }
}
