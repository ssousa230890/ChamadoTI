package br.com.chamadoti.infrastructure;

import br.com.chamadoti.infrastructure.persistence.repository.*;
import br.com.chamadoti.infrastructure.security.TokenConverter;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenConverterTest {
    private final UsuarioJpaRepository usuarios=mock(UsuarioJpaRepository.class);
    private final UsuarioAutenticacaoView view=mock(UsuarioAutenticacaoView.class);
    private final TokenConverter converter=new TokenConverter(usuarios);
    private Jwt token(Object versao){
        var builder=Jwt.withTokenValue("teste").header("alg","HS256").subject("tecnico@example.com").claim("perfil","ADMIN");
        if(versao!=null)builder.claim("ver",versao);
        return builder.build();
    }
    private void ativo(){
        when(usuarios.buscarAutenticacaoPorEmail("tecnico@example.com")).thenReturn(Optional.of(view));
        when(view.isAtivo()).thenReturn(true);when(view.getVersaoAutenticacao()).thenReturn(3L);
        when(view.getEmail()).thenReturn("tecnico@example.com");when(view.getPerfil()).thenReturn("TECNICO");
    }
    @Test void perfilVemDaProjecaoENaoDaClaimSemCarregarEntidade(){
        ativo();var autenticacao=converter.convert(token(3));
        assertEquals("tecnico@example.com",autenticacao.getName());
        assertEquals(List.of("ROLE_TECNICO"),autenticacao.getAuthorities().stream().map(a->a.getAuthority()).toList());
        verify(usuarios).buscarAutenticacaoPorEmail("tecnico@example.com");verifyNoMoreInteractions(usuarios);
    }
    @Test void rejeitaVersaoAusenteTextualOuRevogada(){
        ativo();
        for(Object versao:Arrays.asList(null,"3",2L))assertThrows(OAuth2AuthenticationException.class,()->converter.convert(token(versao)));
    }
    @Test void rejeitaContaInativaOuInexistente(){
        ativo();when(view.isAtivo()).thenReturn(false);
        assertThrows(OAuth2AuthenticationException.class,()->converter.convert(token(3)));
        when(usuarios.buscarAutenticacaoPorEmail("tecnico@example.com")).thenReturn(Optional.empty());
        assertThrows(OAuth2AuthenticationException.class,()->converter.convert(token(3)));
    }
}
