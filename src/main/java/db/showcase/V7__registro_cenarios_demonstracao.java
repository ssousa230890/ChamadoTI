package db.showcase;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Registro aditivo dos seeds V4/V5. Não modifica migrations nem dados de negócio existentes. */
public class V7__registro_cenarios_demonstracao extends BaseJavaMigration {
    @Override public void migrate(Context context) throws Exception {
        var c=context.getConnection();
        try(var s=c.createStatement()) {
            s.execute("""
                CREATE TABLE demo_cenario (
                    chamado_id BIGINT PRIMARY KEY REFERENCES chamado(id),
                    referencia_em TIMESTAMP NOT NULL,
                    versao_esperada BIGINT NOT NULL,
                    ultimo_historico_id BIGINT NOT NULL,
                    quantidade_historico BIGINT NOT NULL
                )
                """);
        }
        // Assinatura de abertura exclusiva dos seeds; não usa faixas de IDs ou só o título.
        String assinatura="""
            from chamado c join historico h on h.chamado_id=c.id
            join usuario u on u.id=c.solicitante_id
            where u.email='solicitante@chamadoti.local' and h.autor_id=u.id
              and h.tipo_evento='ABERTURA' and h.valor_anterior is null and h.valor_novo='ABERTO'
              and h.criado_em=c.aberto_em
              and h.conteudo in ('Chamado registrado pelo solicitante.',
                  'Solicitação registrada com descrição do impacto no setor.')
            """;
        LocalDateTime referencia;
        try(var s=c.createStatement();var r=s.executeQuery("select c.aberto_em "+assinatura+
                " and c.titulo='Solicitar acesso à pasta de projetos'")) {
            if(!r.next())return;
            // V4 cria este cenário exatamente dez minutos antes de sua referência.
            referencia=r.getTimestamp(1,utc()).toLocalDateTime().plusMinutes(10);
            if(r.next())return; // base ambígua: não registra candidatos por aproximação
        }
        try(var s=c.createStatement();var r=s.executeQuery("select distinct c.id,c.versao "+assinatura+" and c.versao=0");
            var historico=c.prepareStatement("select max(id),count(*),max(criado_em) from historico where chamado_id=?");
            var inserir=c.prepareStatement("INSERT INTO demo_cenario VALUES (?,?,?,?,?)")) {
            while(r.next()) {
                historico.setLong(1,r.getLong(1));
                try(var h=historico.executeQuery()) {
                    h.next();
                    // Interações posteriores à carga indicam um cenário já usado: preserve-o.
                    if(h.getTimestamp(3,utc()).toLocalDateTime().isAfter(referencia))continue;
                    inserir.setLong(1,r.getLong(1));inserir.setTimestamp(2,Timestamp.valueOf(referencia),utc());
                    inserir.setLong(3,r.getLong(2));inserir.setLong(4,h.getLong(1));inserir.setLong(5,h.getLong(2));
                    inserir.executeUpdate();
                }
            }
        }
    }
    private static Calendar utc(){return Calendar.getInstance(TimeZone.getTimeZone("UTC"));}
}
