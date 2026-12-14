package br.com.chamadoti.infrastructure.security;

import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioAutenticacaoView;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class IdentidadeAtual {
    private final UsuarioJpaRepository usuarios;
    public IdentidadeAtual(UsuarioJpaRepository usuarios) { this.usuarios = usuarios; }

    public UsuarioAutenticacaoView autenticacao() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName().equals("anonymousUser")) {
            throw new AuthenticationCredentialsNotFoundException("Autenticação necessária.");
        }
        var usuario = usuarios.buscarAutenticacaoPorEmail(auth.getName()).filter(u -> u.isAtivo())
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Usuário indisponível."));
        if (auth.getPrincipal() instanceof OperadorConsole console && console.versaoAutenticacao() != usuario.getVersaoAutenticacao()) {
            throw new AuthenticationCredentialsNotFoundException("Sessão revogada. Entre novamente.");
        }
        if (auth.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt jwt) {
            Object versao = jwt.getClaim("ver");
            if (!(versao instanceof Number numero) || numero.longValue() != usuario.getVersaoAutenticacao()) {
                throw new AuthenticationCredentialsNotFoundException("Token revogado. Entre novamente.");
            }
        }
        if (auth.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_" + usuario.getPerfil()))) {
            throw new AuthenticationCredentialsNotFoundException("Perfil alterado. Entre novamente.");
        }
        return usuario;
    }

    /** Entidade completa somente para casos de uso que realmente precisam de seus dados/mutações. */
    public UsuarioEntity usuario() {
        var identidade = autenticacao();
        return usuarios.findById(identidade.getId())
                .map(u -> org.hibernate.Hibernate.unproxy(u, UsuarioEntity.class))
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Usuário indisponível."));
    }

    public boolean valida() { autenticacao(); return true; }
}
