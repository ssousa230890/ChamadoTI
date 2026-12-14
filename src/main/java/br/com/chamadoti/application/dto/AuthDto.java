package br.com.chamadoti.application.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class AuthDto {
    private AuthDto() {}
    public record Login(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(max=72) String senha) {
        @Override public String toString() { return "Login[credenciais omitidas]"; }
    }
    public record Token(String accessToken, String tokenType, Instant expiraEm, UsuarioDto usuario) {
        @Override public String toString() { return "Token[omitido]"; }
    }
    public record TrocaSenha(@NotBlank @Size(max=72) String senhaAtual, @NotBlank @Size(min=12,max=72) String novaSenha) {
        @Override public String toString() { return "TrocaSenha[omitidas]"; }
    }
}
