package br.com.chamadoti.infrastructure.persistence;

import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.repository.ChamadoRepository;
import br.com.chamadoti.infrastructure.persistence.entity.*;
import br.com.chamadoti.infrastructure.persistence.mapper.ChamadoMapper;
import br.com.chamadoti.infrastructure.persistence.repository.*;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class RepositorioChamadoJpa implements ChamadoRepository {
    private final ChamadoJpaRepository chamados;
    private final UsuarioJpaRepository usuarios;
    private final CategoriaJpaRepository categorias;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public RepositorioChamadoJpa(ChamadoJpaRepository chamados, UsuarioJpaRepository usuarios,
            CategoriaJpaRepository categorias, EntityManager entityManager, JdbcTemplate jdbc) {
        this.chamados = chamados;
        this.usuarios = usuarios;
        this.categorias = categorias;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(Chamado c) {
        ChamadoEntity e = chamados.findById(c.id()).orElse(null);
        boolean novo = e == null;
        if (novo) {
            e = new ChamadoEntity();
            e.id = c.id();
            e.protocolo = "INC-%d-%04d".formatted(c.abertura().getYear(), c.id());
            e.tipo = "INCIDENTE";
            e.categoria = categorias.findByNome("Geral").orElseThrow(() -> new IllegalStateException("Categoria Geral não cadastrada."));
            e.impacto = "MEDIO";
            e.urgencia = "MEDIA";
            e.abertoEm = c.abertura();
            var regra = jdbc.queryForMap("SELECT primeira_resposta_minutos, resolucao_minutos FROM regra_sla WHERE categoria_id = ? AND prioridade = ?", e.categoria.id, c.prioridade().name());
            e.limitePrimeiraResposta = c.abertura().plusMinutes(((Number)regra.get("primeira_resposta_minutos")).longValue());
            e.limiteResolucao = c.abertura().plusMinutes(((Number)regra.get("resolucao_minutos")).longValue());
        }
        e.titulo = c.titulo();
        e.descricao = c.descricao();
        e.solicitante = usuario(c.solicitante().email(), c.solicitante().nome(), "SOLICITANTE", null);
        e.tecnico = c.tecnico() == null ? null : c.tecnico().usuarioId() == null
                ? usuario(emailTecnico(c.tecnico()), c.tecnico().nome(), "TECNICO", c.tecnico().especialidade())
                : usuarios.findById(c.tecnico().usuarioId()).orElseThrow();
        if (!novo && c.status() == StatusChamado.RESOLVIDO && e.status != StatusChamado.RESOLVIDO) {
            e.resolvidoEm = LocalDateTime.now();
        }
        e.status = c.status();
        e.prioridade = c.prioridade();
        e.solucao = c.resolucao();
        chamados.saveAndFlush(e);
    }

    private UsuarioEntity usuario(String email, String nome, String perfil, String especialidade) {
        String normalizado = email.strip().toLowerCase(Locale.ROOT);
        return usuarios.findByEmail(normalizado).orElseGet(() -> {
            UsuarioEntity u = new UsuarioEntity();
            u.nome = nome;
            u.email = normalizado;
            u.perfil = perfil;
            u.especialidade = especialidade;
            // A identidade antiga não comprova autenticação. A conta só será ativada pela gestão de usuários.
            u.ativo = false;
            u.senhaHash = new BCryptPasswordEncoder().encode(UUID.randomUUID().toString());
            u.criadoEm = LocalDateTime.now();
            return usuarios.saveAndFlush(u);
        });
    }

    private static String emailTecnico(Tecnico tecnico) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest((tecnico.nome() + "\n" + tecnico.especialidade()).getBytes(StandardCharsets.UTF_8));
            return "legado-tecnico-" + HexFormat.of().formatHex(digest) + "@local.invalid";
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    @Override @Transactional(readOnly = true)
    public Optional<Chamado> buscarPorId(long id) { return chamados.findById(id).map(ChamadoMapper::dominio); }

    @Override @Transactional(readOnly = true)
    public List<Chamado> listar() {
        return List.copyOf(chamados.findAll(org.springframework.data.domain.Sort.by("id")).stream().map(ChamadoMapper::dominio).toList());
    }

    @Override
    public long proximoId() {
        return ((Number) entityManager.createNativeQuery("SELECT nextval('chamado_id_seq')").getSingleResult()).longValue();
    }
}
