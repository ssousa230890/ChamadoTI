package br.com.chamadoti.infrastructure.persistence.repository;

/** Projeção fechada: não contém foto, senha ou demais dados de apresentação. */
public interface UsuarioAutenticacaoView {
    Long getId();
    String getEmail();
    String getPerfil();
    boolean isAtivo();
    long getVersaoAutenticacao();
}
