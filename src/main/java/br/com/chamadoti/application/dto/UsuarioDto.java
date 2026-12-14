package br.com.chamadoti.application.dto;

import br.com.chamadoti.domain.usuario.Perfil;
import jakarta.validation.constraints.*;

public record UsuarioDto(Long id, String nome, String email, Perfil perfil, String especialidade, boolean ativo, String foto) {
    public UsuarioDto(Long id,String nome,String email,Perfil perfil,String especialidade,boolean ativo){this(id,nome,email,perfil,especialidade,ativo,null);}
    public record Criacao(@NotBlank @Size(max=160) String nome, @NotBlank @Email @Size(max=254) String email,
            @NotBlank @Size(min=12,max=72) String senha, @NotNull Perfil perfil, @Size(max=160) String especialidade,
            @Size(max=1400000) String foto) {
        public Criacao(String nome,String email,String senha,Perfil perfil,String especialidade){this(nome,email,senha,perfil,especialidade,null);}
        @Override public String toString() { return "Criacao[credenciais omitidas]"; }
    }
    public record Atualizacao(@NotBlank @Size(max=160) String nome, @NotNull Perfil perfil,
            @Size(max=160) String especialidade, @NotNull Boolean ativo, @Size(max=1400000) String foto) {
        public Atualizacao(String nome,Perfil perfil,String especialidade,Boolean ativo){this(nome,perfil,especialidade,ativo,null);}
    }
    public record NovaSenha(@NotBlank @Size(min=12,max=72) String senha) {
        @Override public String toString() { return "NovaSenha[omitida]"; }
    }
}
