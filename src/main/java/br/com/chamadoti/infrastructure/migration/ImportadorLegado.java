package br.com.chamadoti.infrastructure.migration;

import br.com.chamadoti.domain.chamado.Chamado;
import br.com.chamadoti.domain.repository.ChamadoRepository;
import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImportadorLegado {
    private final ChamadoRepository repository;
    private final JdbcTemplate jdbc;

    public ImportadorLegado(ChamadoRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    /** Importação explícita, em banco sem chamados, com rollback integral em caso de erro. */
    @Transactional(rollbackFor = Exception.class)
    public int importar(Path origem) throws IOException {
        Path arquivo = origem.toAbsolutePath().normalize();
        byte[] conteudo = Files.readAllBytes(arquivo);
        String checksum;
        try { checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(conteudo)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        var anteriores = jdbc.queryForList("SELECT checksum FROM importacao_legada WHERE origem = ?", String.class, arquivo.toString());
        if (!anteriores.isEmpty()) {
            if (!anteriores.getFirst().equals(checksum)) throw new IllegalStateException("O TSV já importado foi alterado. Revise o arquivo antes de uma nova migração.");
            return 0;
        }
        if (jdbc.queryForObject("SELECT COUNT(*) FROM chamado", Long.class) != 0) {
            throw new IllegalStateException("A importação exige banco sem chamados para preservar os IDs antigos.");
        }
        var chamados = new RepositorioChamado(arquivo).listar();
        Path backup = arquivo.resolveSibling(arquivo.getFileName() + ".antes-jpa.bak");
        if (!Files.exists(backup)) Files.copy(arquivo, backup);
        for (Chamado chamado : chamados) {
            repository.salvar(chamado);
            jdbc.update("""
                INSERT INTO historico (chamado_id, autor_id, tipo_evento, visibilidade, conteudo)
                SELECT id, solicitante_id, 'IMPORTACAO', 'INTERNO', ? FROM chamado WHERE id = ?
                """, "Importado do TSV legado. Sem autenticação original; técnico identificado somente por nome/especialidade. Datas de resposta e resolução antigas não estavam disponíveis.", chamado.id());
        }
        long maiorId = chamados.stream().mapToLong(Chamado::id).max().orElse(0);
        // Sequências são independentes de transação: lacunas são permitidas, reutilização de IDs não.
        while (repository.proximoId() <= maiorId) { /* avança até superar os IDs importados */ }
        jdbc.update("INSERT INTO importacao_legada (origem, checksum, registros_importados) VALUES (?, ?, ?)", arquivo.toString(), checksum, chamados.size());
        return chamados.size();
    }
}
