package br.com.chamadoti.infrastructure;

import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.repository.ChamadoRepository;
import br.com.chamadoti.infrastructure.migration.ImportadorLegado;
import br.com.chamadoti.infrastructure.migration.RepositorioChamado;
import java.nio.file.Files;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = AplicacaoWeb.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.datasource.url=jdbc:h2:mem:importtest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@org.springframework.test.context.ActiveProfiles("test")
class ImportacaoLegadaTest {
    @Autowired ImportadorLegado importador;
    @Autowired ChamadoRepository repository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach void limpar() {
        jdbc.update("DELETE FROM historico");
        jdbc.update("DELETE FROM chamado");
        jdbc.update("DELETE FROM importacao_legada");
    }

    @Test void importaSemDuplicarEPreservaArquivo() throws Exception {
        var arquivo = Files.createTempDirectory("legado-").resolve("chamados.tsv");
        var antigo = new RepositorioChamado(arquivo);
        var chamado = registro(41, "Conexão indisponível");
        antigo.salvar(chamado);
        byte[] original = Files.readAllBytes(arquivo);
        assertEquals(1, importador.importar(arquivo));
        assertEquals(chamado, repository.buscarPorId(41).orElseThrow());
        assertEquals(0, importador.importar(arquivo));
        assertEquals(1, repository.listar().size());
        assertTrue(repository.proximoId() > 41);
        assertArrayEquals(original, Files.readAllBytes(arquivo));
        assertArrayEquals(original, Files.readAllBytes(arquivo.resolveSibling("chamados.tsv.antes-jpa.bak")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM historico WHERE tipo_evento='IMPORTACAO'", Integer.class));
        assertFalse(jdbc.queryForObject("SELECT ativo FROM usuario WHERE email='jose@example.com'", Boolean.class));
        Files.writeString(arquivo, "alterado");
        assertThrows(IllegalStateException.class, () -> importador.importar(arquivo));
    }

    @Test void falhaNoSegundoRegistroReverteImportacaoInteira() throws Exception {
        var arquivo = Files.createTempDirectory("legado-invalido-").resolve("chamados.tsv");
        var antigo = new RepositorioChamado(arquivo);
        antigo.salvar(registro(51, "Registro válido"));
        antigo.salvar(registro(52, "x".repeat(161)));
        assertThrows(RuntimeException.class, () -> importador.importar(arquivo));
        assertTrue(repository.listar().isEmpty());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM importacao_legada", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM historico", Integer.class));
    }

    private static Chamado registro(long id, String titulo) {
        return new Chamado(id, titulo, "Após uma atualização, não conecta.",
                new Solicitante("José", "jose@example.com"), Prioridade.ALTA,
                StatusChamado.ABERTO, null, LocalDateTime.of(2026,12,4,10,0), null);
    }
}
