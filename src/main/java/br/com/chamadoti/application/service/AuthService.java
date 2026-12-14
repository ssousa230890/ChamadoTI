package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.*;
import br.com.chamadoti.domain.exception.RegraNegocioException;
import br.com.chamadoti.domain.usuario.Perfil;
import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import br.com.chamadoti.infrastructure.security.OperadorConsole;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UsuarioJpaRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final IdentidadeAtual identidade;
    private static final String DUMMY = "$2a$12$tJio6qXdJKR7xKNcwxj9Su74lyKmb/SeE6uepSQPqo1weRISzJKZq";

    public AuthService(UsuarioJpaRepository usuarios, PasswordEncoder encoder, JwtEncoder jwt, IdentidadeAtual identidade) {
        this.usuarios = usuarios; this.encoder = encoder; this.jwt = jwt; this.identidade = identidade;
    }

    public UsuarioDto autenticar(String email, String senha) {
        var u = usuarios.findByEmail(email == null ? "" : email.strip().toLowerCase(Locale.ROOT)).orElse(null);
        boolean valida = senha != null && senha.getBytes(StandardCharsets.UTF_8).length <= 72
                && encoder.matches(senha, u == null ? DUMMY : u.senhaHash);
        if (!valida || u == null || !u.ativo) throw new BadCredentialsException("E-mail ou senha inválidos.");
        return dto(u);
    }

    @Transactional(readOnly = true)
    public AuthDto.Token login(AuthDto.Login entrada) {
        UsuarioDto usuario = autenticar(entrada.email(), entrada.senha());
        UsuarioEntity u = usuarios.findByEmail(usuario.email()).orElseThrow();
        Instant agora = Instant.now(), expira = agora.plusSeconds(900);
        var claims = JwtClaimsSet.builder().issuer("chamadoti").subject(u.email).audience(List.of("chamadoti"))
                .issuedAt(agora).expiresAt(expira).id(UUID.randomUUID().toString()).claim("ver", u.versaoAutenticacao).build();
        String token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthDto.Token(token, "Bearer", expira, usuario);
    }

    public Authentication autenticarConsole(String email, String senha) {
        UsuarioDto u = autenticar(email, senha);
        var registro = usuarios.findByEmail(u.email()).orElseThrow();
        return UsernamePasswordAuthenticationToken.authenticated(new OperadorConsole(u.email(), registro.versaoAutenticacao), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + u.perfil())));
    }

    @PreAuthorize("isAuthenticated()")
    public UsuarioDto atual() { return dto(identidade.usuario()); }

    @Transactional @PreAuthorize("isAuthenticated()")
    public void trocarSenha(AuthDto.TrocaSenha entrada) {
        UsuarioEntity u = identidade.usuario();
        if (!encoder.matches(entrada.senhaAtual(), u.senhaHash)) throw new BadCredentialsException("Senha atual inválida.");
        validarSenha(entrada.novaSenha());
        u.senhaHash = encoder.encode(entrada.novaSenha()); u.versaoAutenticacao++;
        usuarios.save(u);
    }

    @Transactional @PreAuthorize("isAuthenticated()")
    public void logout() {
        var u = identidade.usuario(); u.versaoAutenticacao++; usuarios.save(u);
    }

    public static void validarSenha(String senha) {
        if (senha == null || senha.length() < 12 || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new RegraNegocioException("A senha deve ter ao menos 12 caracteres e no máximo 72 bytes em UTF-8.");
        }
    }

    public static UsuarioDto dto(UsuarioEntity u) {
        u = org.hibernate.Hibernate.unproxy(u, UsuarioEntity.class);
        return new UsuarioDto(u.id, u.nome, u.email, Perfil.valueOf(u.perfil), u.especialidade, u.ativo, u.foto);
    }
}
