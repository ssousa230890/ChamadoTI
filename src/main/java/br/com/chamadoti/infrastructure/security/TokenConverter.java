package br.com.chamadoti.infrastructure.security;

import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class TokenConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final UsuarioJpaRepository usuarios;
    public TokenConverter(UsuarioJpaRepository usuarios) { this.usuarios = usuarios; }
    @Override public AbstractAuthenticationToken convert(Jwt jwt) {
        var u = usuarios.buscarAutenticacaoPorEmail(jwt.getSubject()).filter(x -> x.isAtivo()).orElseThrow(TokenConverter::invalido);
        Object versao = jwt.getClaim("ver");
        if (!(versao instanceof Number numero) || numero.longValue() != u.getVersaoAutenticacao()) throw invalido();
        // O perfil vem do banco. Alterações administrativas não dependem da expiração do token.
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + u.getPerfil())), u.getEmail());
    }
    private static OAuth2AuthenticationException invalido() {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_token"), "Token inválido ou revogado.");
    }
}
