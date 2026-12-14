package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.UsuarioDto;
import br.com.chamadoti.domain.exception.*;
import br.com.chamadoti.domain.usuario.Perfil;
import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
public class UsuarioService {
    private final UsuarioJpaRepository usuarios;
    private final PasswordEncoder encoder;
    private final IdentidadeAtual identidade;
    public UsuarioService(UsuarioJpaRepository usuarios, PasswordEncoder encoder, IdentidadeAtual identidade) {
        this.usuarios=usuarios; this.encoder=encoder; this.identidade=identidade;
    }
    @Transactional(readOnly=true)
    public Page<UsuarioDto> listar(Pageable pageable) {
        var pagina=PageRequest.of(Math.max(0,pageable.getPageNumber()),Math.min(100,Math.max(1,pageable.getPageSize())),Sort.by("id"));
        return usuarios.findAll(pagina).map(AuthService::dto);
    }
    @Transactional(readOnly=true)
    public UsuarioDto buscar(long id) {
        return usuarios.findById(id).map(AuthService::dto).orElseThrow(()->new RecursoNaoEncontradoException("Usuário não encontrado."));
    }
    public UsuarioDto criar(UsuarioDto.Criacao entrada) {
        AuthService.validarSenha(entrada.senha());
        String email=entrada.email().strip().toLowerCase(Locale.ROOT);
        if (usuarios.findByEmail(email).isPresent()) throw new RegraNegocioException("E-mail já cadastrado.");
        var u=new UsuarioEntity();u.nome=entrada.nome().strip();u.email=email;u.perfil=entrada.perfil().name();
        u.especialidade=especialidade(entrada.perfil(),entrada.especialidade());
        u.foto=FotoTecnico.normalizar(entrada.foto(),entrada.perfil());
        u.senhaHash=encoder.encode(entrada.senha());u.ativo=true;u.criadoEm=LocalDateTime.now();
        return AuthService.dto(usuarios.saveAndFlush(u));
    }
    public UsuarioDto atualizar(long id, UsuarioDto.Atualizacao entrada) {
        // Bloqueio em ordem fixa impede duas operações de removerem simultaneamente o último administrador.
        var admins=usuarios.findByPerfilOrderById("ADMIN");
        var u=usuarios.findById(id).orElseThrow(()->new RecursoNaoEncontradoException("Usuário não encontrado."));
        boolean removeAdmin=u.ativo && u.perfil.equals("ADMIN") && (!entrada.ativo() || entrada.perfil()!=Perfil.ADMIN);
        if (removeAdmin && admins.stream().filter(a->a.ativo).count()<=1) throw new RegraNegocioException("Mantenha ao menos um administrador ativo.");
        if (u.id.equals(identidade.autenticacao().getId()) && (!entrada.ativo() || entrada.perfil()!=Perfil.ADMIN)) {
            throw new RegraNegocioException("Você não pode desativar ou remover seu próprio perfil administrador.");
        }
        u.nome=entrada.nome().strip();u.perfil=entrada.perfil().name();u.ativo=entrada.ativo();
        u.especialidade=especialidade(entrada.perfil(),entrada.especialidade());u.versaoAutenticacao++;
        if(entrada.perfil()!=Perfil.TECNICO)u.foto=null;
        else if(entrada.foto()!=null)u.foto=FotoTecnico.normalizar(entrada.foto(),entrada.perfil());
        return AuthService.dto(usuarios.saveAndFlush(u));
    }
    public void redefinirSenha(long id, UsuarioDto.NovaSenha entrada) {
        AuthService.validarSenha(entrada.senha());
        var u=usuarios.findById(id).orElseThrow(()->new RecursoNaoEncontradoException("Usuário não encontrado."));
        u.senhaHash=encoder.encode(entrada.senha());u.versaoAutenticacao++;usuarios.save(u);
    }
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    @Transactional(readOnly=true)
    public List<UsuarioDto> tecnicos() {
        return usuarios.findByAtivoTrueAndPerfilIn(List.of("TECNICO","ADMIN")).stream().map(AuthService::dto).toList();
    }
    private static String especialidade(Perfil perfil,String valor) {
        if (perfil==Perfil.TECNICO && (valor==null||valor.isBlank())) throw new RegraNegocioException("Informe a especialidade do técnico.");
        return valor==null||valor.isBlank()?null:valor.strip();
    }
}
