package br.com.chamadoti.infrastructure.security;

import java.security.Principal;

public record OperadorConsole(String email, long versaoAutenticacao) implements Principal {
    @Override public String getName() { return email; }
}
