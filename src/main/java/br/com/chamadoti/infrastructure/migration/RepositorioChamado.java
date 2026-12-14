package br.com.chamadoti.infrastructure.migration;

import br.com.chamadoti.domain.chamado.Prioridade;
import br.com.chamadoti.domain.chamado.StatusChamado;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import br.com.chamadoti.domain.chamado.Chamado;
import br.com.chamadoti.domain.chamado.Solicitante;
import br.com.chamadoti.domain.chamado.Tecnico;
import br.com.chamadoti.domain.repository.ChamadoRepository;

/** Arquivo TSV UTF-8 com campos textuais em Base64; aceita tabs e quebras de linha. */
public final class RepositorioChamado implements ChamadoRepository {
    private final Path arquivo;
    private final Map<Long, Chamado> chamados = new LinkedHashMap<>();

    public RepositorioChamado(Path arquivo) throws IOException {
        this.arquivo = arquivo.toAbsolutePath();
        if (Files.exists(this.arquivo)) {
            int linha = 0;
            for (String registro : Files.readAllLines(this.arquivo, StandardCharsets.UTF_8)) {
                linha++;
                try {
                    Chamado chamado = decodificar(registro);
                    if (chamados.putIfAbsent(chamado.id(), chamado) != null) {
                        throw new IllegalArgumentException("ID duplicado");
                    }
                } catch (RuntimeException e) {
                    throw new IOException("Arquivo inválido na linha " + linha + ".", e);
                }
            }
        }
    }

    @Override
    public void salvar(Chamado chamado) throws IOException {
        Map<Long, Chamado> novos = new LinkedHashMap<>(chamados);
        novos.put(chamado.id(), chamado);
        Files.createDirectories(arquivo.getParent());
        Path temporario = Files.createTempFile(arquivo.getParent(), "chamados-", ".tmp");
        try {
            Files.write(temporario, novos.values().stream().map(RepositorioChamado::codificar).toList(),
                    StandardCharsets.UTF_8);
            try {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
            }
            chamados.clear();
            chamados.putAll(novos);
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    @Override
    public Optional<Chamado> buscarPorId(long id) { return Optional.ofNullable(chamados.get(id)); }

    @Override
    public List<Chamado> listar() { return List.copyOf(chamados.values()); }

    @Override
    public long proximoId() {
        return Math.addExact(chamados.keySet().stream().mapToLong(Long::longValue).max().orElse(0), 1);
    }

    private static String texto(String valor) {
        return Base64.getEncoder().encodeToString(valor.getBytes(StandardCharsets.UTF_8));
    }

    private static String ler(String valor) {
        return new String(Base64.getDecoder().decode(valor), StandardCharsets.UTF_8);
    }

    private static String codificar(Chamado c) {
        return String.join("\t", Long.toString(c.id()), texto(c.titulo()), texto(c.descricao()),
                texto(c.solicitante().nome()), texto(c.solicitante().email()), c.prioridade().name(),
                c.status().name(), c.abertura().toString(),
                c.tecnico() == null ? "" : texto(c.tecnico().nome()),
                c.tecnico() == null ? "" : texto(c.tecnico().especialidade()),
                c.resolucao() == null ? "" : texto(c.resolucao()));
    }

    private static Chamado decodificar(String linha) {
        String[] p = linha.split("\t", -1);
        if (p.length != 11) throw new IllegalArgumentException("Quantidade de campos inválida");
        if (p[8].isEmpty() != p[9].isEmpty()) throw new IllegalArgumentException("Técnico incompleto");
        return new Chamado(Long.parseLong(p[0]), ler(p[1]), ler(p[2]),
                new Solicitante(ler(p[3]), ler(p[4])), Prioridade.valueOf(p[5]),
                StatusChamado.valueOf(p[6]), p[8].isEmpty() ? null : new Tecnico(ler(p[8]), ler(p[9])),
                LocalDateTime.parse(p[7]), p[10].isEmpty() ? null : ler(p[10]));
    }
}
