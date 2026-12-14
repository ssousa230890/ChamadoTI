package br.com.chamadoti.infrastructure;

import java.nio.file.Files;
import java.sql.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class MigrationsTest {
    @Test void migrationsArquivoSeedEReinicio() throws Exception {
        var pasta = Files.createTempDirectory("chamadoti-db-");
        String url = "jdbc:h2:file:" + pasta.resolve("banco").toAbsolutePath().toString().replace('\\','/') + ";MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE";
        var flyway = Flyway.configure().dataSource(url, "sa", "")
                .locations("classpath:db/migration", "classpath:db/demo").load();
        assertEquals(4, flyway.migrate().migrationsExecuted);
        assertEquals(0, flyway.migrate().migrationsExecuted);
        try (var c = DriverManager.getConnection(url, "sa", "")) {
            assertEquals(4, numero(c, "SELECT COUNT(*) FROM categoria"));
            assertEquals(16, numero(c, "SELECT COUNT(*) FROM regra_sla"));
            assertEquals(3, numero(c, "SELECT COUNT(*) FROM usuario"));
            try (var q = c.createStatement(); var r = q.executeQuery("SELECT senha_hash FROM usuario WHERE perfil = 'ADMIN'")) {
                assertTrue(r.next());
                assertTrue(new BCryptPasswordEncoder().matches("ChamadoTI@2026", r.getString(1)));
            }
            try (var q = c.prepareStatement("UPDATE usuario SET nome = ? WHERE perfil = 'SOLICITANTE'")) {
                q.setString(1, "José da Conceição"); q.executeUpdate();
            }
            assertThrows(SQLException.class, () -> c.createStatement().executeUpdate("INSERT INTO regra_sla (categoria_id, prioridade, primeira_resposta_minutos, resolucao_minutos) VALUES (999999,'ALTA',60,480)"));
        }
        // Reabrir uma conexão após o fechamento do banco lê os dados do arquivo.
        try (var c = DriverManager.getConnection(url, "sa", ""); var q = c.createStatement();
             var r = q.executeQuery("SELECT nome FROM usuario WHERE perfil = 'SOLICITANTE'")) {
            assertTrue(r.next()); assertEquals("José da Conceição", r.getString(1));
        }
    }

    @Test void cargaProdNaoCriaUsuariosDemonstrativos() throws Exception {
        String url = "jdbc:h2:mem:prodseed;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        var flyway = Flyway.configure().dataSource(url, "sa", "")
                .locations("classpath:db/migration", "classpath:db/prod").load();
        assertEquals(4, flyway.migrate().migrationsExecuted);
        try (var c = DriverManager.getConnection(url, "sa", "")) {
            assertEquals(0, numero(c, "SELECT COUNT(*) FROM usuario"));
            assertEquals(4, numero(c, "SELECT COUNT(*) FROM categoria"));
        }
    }

    private static long numero(Connection c, String sql) throws SQLException {
        try (var q = c.createStatement(); var r = q.executeQuery(sql)) { r.next(); return r.getLong(1); }
    }

    @Test void registroDemoAtualizaBaseExistenteSemAlterarMigrationsAnteriores() throws Exception {
        String url="jdbc:h2:mem:upgrade-demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        String[] locais={"classpath:db/migration","classpath:db/demo","classpath:db/showcase"};
        var anterior=Flyway.configure().dataSource(url,"sa","").locations(locais).target("6").load();
        assertEquals(6,anterior.migrate().migrationsExecuted);
        var checksums=java.util.Arrays.stream(anterior.info().applied()).map(m->m.getVersion()+":"+m.getChecksum()).toList();
        try(var c=DriverManager.getConnection(url,"sa","");var s=c.createStatement()) {
            // Um usuário já operou o cenário usado como referência de tempo antes da V7.
            s.executeUpdate("UPDATE chamado SET status='EM_TRIAGEM',versao=1 WHERE titulo='Solicitar acesso à pasta de projetos'");
        }
        var atual=Flyway.configure().dataSource(url,"sa","").locations(locais).load();
        assertEquals(1,atual.migrate().migrationsExecuted);
        assertEquals(checksums,java.util.Arrays.stream(atual.info().applied()).limit(6).map(m->m.getVersion()+":"+m.getChecksum()).toList());
        try(var c=DriverManager.getConnection(url,"sa","");var s=c.createStatement()) {
            assertEquals(23,numero(c,"select count(*) from demo_cenario"));
            assertEquals(24,numero(c,"select count(*) from chamado"));
        }
        assertEquals(0,atual.migrate().migrationsExecuted);
    }
}
