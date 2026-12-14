package db.showcase;

import java.sql.*;
import java.time.*;
import java.util.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Carga opcional de apresentação; nunca incluída nas locations de produção. */
public class V4__cenarios_demonstracao extends BaseJavaMigration {
    private record Cenario(String titulo, String descricao, String categoria, String tipo,
                           String prioridade, String status, long idadeMinutos) {}

    @Override public void migrate(Context context) throws Exception {
        var c = context.getConnection();
        var zona = ZoneId.of(context.getConfiguration().getPlaceholders()
                .getOrDefault("demo-zone", "America/Sao_Paulo"));
        var agora = LocalDateTime.now(zona).withNano(0);
        long solicitante = id(c, "SELECT id FROM usuario WHERE email='solicitante@chamadoti.local'");
        long tecnico = id(c, "SELECT id FROM usuario WHERE email='tecnico@chamadoti.local'");
        var artigos = new HashMap<String, Long>();
        for (var categoria : List.of("Hardware", "Software", "Redes", "Geral")) {
            long categoriaId = categoria(c, categoria);
            String titulo = switch (categoria) {
                case "Hardware" -> "Impressora: limpeza da fila e teste de impressão";
                case "Software" -> "Recuperar acesso ao sistema acadêmico";
                case "Redes" -> "Diagnóstico de conexão Wi-Fi e VPN";
                default -> "Solicitar acesso e configurar autenticação em duas etapas";
            };
            try (var p = c.prepareStatement("""
                    INSERT INTO artigo (categoria_id,autor_id,titulo,conteudo,publicado,atualizado_em)
                    VALUES (?,?,?,?,TRUE,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                p.setLong(1, categoriaId); p.setLong(2, tecnico); p.setString(3, titulo);
                p.setString(4, switch (categoria) {
                    case "Hardware" -> "1. Confira alimentação, cabo e conexão do equipamento.\n2. Para impressoras, remova trabalhos travados e reinstale o driver homologado; para projetores, confira a entrada HDMI.\n3. Execute um teste acompanhado pelo solicitante. Registre modelo, driver e resultado antes de substituir peças.";
                    case "Software" -> "1. Confirme a identidade do solicitante pelo procedimento institucional.\n2. Verifique bloqueio da conta e disponibilidade do portal. Desbloqueie ou solicite recuperação pelo e-mail cadastrado.\n3. Valide o login sem solicitar a senha do usuário e registre o resultado.";
                    case "Redes" -> "1. Confira conexão local e alcance do gateway.\n2. Verifique o perfil Wi-Fi/VPN institucional, certificado e resolução DNS.\n3. Reaplique o perfil homologado e valide o acesso a um recurso interno. Em falha coletiva, acione a equipe de redes.";
                    default -> "1. Confirme a autorização da coordenação para acesso institucional.\n2. Oriente o cadastro do aplicativo autenticador e a guarda segura dos códigos de recuperação.\n3. Configure o perfil autorizado e valide o acesso com o solicitante, sem compartilhar credenciais.";
                });
                data(p, 5, agora.minusDays(15)); p.executeUpdate();
                try (var r = p.getGeneratedKeys()) { r.next(); artigos.put(categoria, r.getLong(1)); }
            }
        }
        var cenarios = List.of(
            new Cenario("Impressora da secretaria não imprime", "A fila da impressora da secretaria está parada desde a troca de toner. Três estações apresentam o mesmo erro.", "Hardware", "INCIDENTE", "MEDIA", "FECHADO", 14*1440+80),
            new Cenario("Acesso ao sistema acadêmico bloqueado", "Após tentativas de login, a conta ficou bloqueada. A matrícula precisa ser conferida pela secretaria.", "Software", "INCIDENTE", "ALTA", "RESOLVIDO", 12*1440+120),
            new Cenario("VPN desconecta durante trabalho remoto", "A conexão é interrompida após alguns minutos. Internet residencial funciona normalmente em outros serviços.", "Redes", "INCIDENTE", "MEDIA", "FECHADO", 10*1440+65),
            new Cenario("Configuração de autenticação em duas etapas", "Solicito orientação para cadastrar o autenticador no novo celular e guardar os códigos de recuperação.", "Geral", "REQUISICAO_SERVICO", "BAIXA", "RESOLVIDO", 8*1440+45),
            new Cenario("Projetor da sala 204 sem imagem", "O projetor liga, mas não reconhece a entrada HDMI do computador utilizado nas aulas.", "Hardware", "INCIDENTE", "MEDIA", "RESOLVIDO", 6*1440+90),
            new Cenario("Como recuperar a senha do portal?", "Não recebo o e-mail de recuperação do portal acadêmico. Já verifiquei a pasta de spam.", "Software", "DUVIDA", "BAIXA", "FECHADO", 4*1440+30),
            new Cenario("Instalação duplicada de editor de PDF", "A solicitação foi registrada duas vezes; o atendimento continuará no chamado original.", "Software", "REQUISICAO_SERVICO", "BAIXA", "CANCELADO", 3*1440+60),
            new Cenario("Validar impressão após ajuste de driver", "O driver foi reinstalado. Aguardamos o teste de impressão de um documento pela secretaria.", "Hardware", "INCIDENTE", "BAIXA", "AGUARDANDO_USUARIO", 1440+120),
            new Cenario("Preparar notebook para nova bolsista", "Configurar perfil institucional e ferramentas de escritório para início das atividades amanhã.", "Geral", "REQUISICAO_SERVICO", "BAIXA", "EM_ATENDIMENTO", 1440+30),
            new Cenario("Planilha fecha ao importar relatório", "O aplicativo encerra ao abrir o relatório mensal. O arquivo de exemplo foi separado para diagnóstico.", "Software", "INCIDENTE", "MEDIA", "EM_ATENDIMENTO", 480),
            new Cenario("Rede do laboratório de informática indisponível", "Todas as estações do laboratório estão sem acesso ao servidor de aulas. A turma aguarda a restauração do serviço.", "Redes", "INCIDENTE", "CRITICA", "EM_ATENDIMENTO", 205),
            new Cenario("Sistema de matrículas indisponível", "O portal retorna erro para toda a secretaria durante o período de matrículas. Atendimento presencial está interrompido.", "Software", "INCIDENTE", "CRITICA", "EM_ATENDIMENTO", 195),
            new Cenario("Servidor de arquivos sem acesso", "Os setores não conseguem abrir as pastas compartilhadas. A equipe investiga falha no armazenamento e acompanha a recuperação.", "Redes", "INCIDENTE", "CRITICA", "EM_ATENDIMENTO", 300),
            new Cenario("Monitor da recepção apresenta cintilação", "A tela apresenta cintilação intermitente. Precisamos avaliar cabo e fonte antes de substituir o monitor.", "Hardware", "INCIDENTE", "BAIXA", "EM_TRIAGEM", 20),
            new Cenario("Solicitar acesso à pasta de projetos", "Necessito acesso de leitura à pasta de projetos para consultar os documentos da equipe. Aprovação da coordenação será anexada.", "Geral", "REQUISICAO_SERVICO", "MEDIA", "ABERTO", 10)
        );
        for (var s : cenarios) {
            long chamado = id(c, "SELECT nextval('chamado_id_seq')");
            long cat = categoria(c, s.categoria());
            int resposta, resolucao;
            try (var p = c.prepareStatement("SELECT primeira_resposta_minutos,resolucao_minutos FROM regra_sla WHERE categoria_id=? AND prioridade=?")) {
                p.setLong(1, cat); p.setString(2, s.prioridade());
                try (var r = p.executeQuery()) { r.next(); resposta = r.getInt(1); resolucao = r.getInt(2); }
            }
            var abertura = agora.minusMinutes(s.idadeMinutos());
            boolean atendido = !List.of("ABERTO", "EM_TRIAGEM", "CANCELADO").contains(s.status());
            boolean concluido = List.of("RESOLVIDO", "FECHADO").contains(s.status());
            var primeira = atendido ? abertura.plusMinutes(Math.min(5, resposta)) : null;
            var fim = concluido ? abertura.plusMinutes(Math.min(90, resolucao / 2)) : null;
            String solucao = concluido ? "Procedimento do artigo aplicado e validado com o solicitante. Serviço restabelecido e teste funcional concluído." : null;
            String prefixo = switch (s.tipo()) { case "INCIDENTE" -> "INC"; case "DUVIDA" -> "DUV"; default -> "REQ"; };
            String impacto = switch (s.prioridade()) { case "CRITICA", "ALTA" -> "ALTO"; case "MEDIA" -> "MEDIO"; default -> "BAIXO"; };
            String urgencia = switch (s.prioridade()) { case "CRITICA", "ALTA" -> "ALTA"; case "MEDIA" -> "MEDIA"; default -> "BAIXA"; };
            try (var p = c.prepareStatement("""
                    INSERT INTO chamado (id,protocolo,solicitante_id,tecnico_id,categoria_id,artigo_solucao_id,
                    tipo,titulo,descricao,status,prioridade,impacto,urgencia,aberto_em,primeira_resposta_em,
                    limite_primeira_resposta,limite_resolucao,resolvido_em,fechado_em,cancelado_em,solucao)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """)) {
                p.setLong(1, chamado); p.setString(2, "%s-%d-%04d".formatted(prefixo, abertura.getYear(), chamado));
                p.setLong(3, solicitante); p.setObject(4, atendido ? tecnico : null); p.setLong(5, cat);
                p.setObject(6, concluido ? artigos.get(s.categoria()) : null); p.setString(7, s.tipo());
                p.setString(8, s.titulo()); p.setString(9, s.descricao()); p.setString(10, s.status());
                p.setString(11, s.prioridade()); p.setString(12, impacto); p.setString(13, urgencia);
                data(p, 14, abertura); data(p, 15, primeira); data(p, 16, abertura.plusMinutes(resposta));
                data(p, 17, abertura.plusMinutes(resolucao)); data(p, 18, fim);
                data(p, 19, "FECHADO".equals(s.status()) ? fim.plusMinutes(30) : null);
                data(p, 20, "CANCELADO".equals(s.status()) ? abertura.plusMinutes(15) : null);
                p.setString(21, solucao); p.executeUpdate();
            }
            evento(c, chamado, solicitante, "ABERTURA", "Chamado registrado pelo solicitante.", null, "ABERTO", abertura);
            if (!"ABERTO".equals(s.status()) && !"CANCELADO".equals(s.status())) {
                evento(c, chamado, tecnico, "ALTERACAO_STATUS", "Triagem iniciada: categoria e impacto conferidos.", "ABERTO", "EM_TRIAGEM", abertura.plusMinutes(1));
            }
            if (atendido) {
                evento(c, chamado, tecnico, "ATRIBUICAO", "Técnico assumiu o atendimento.", "EM_TRIAGEM", "EM_ATENDIMENTO", abertura.plusMinutes(2));
                evento(c, chamado, tecnico, "COMENTARIO", "Recebemos a solicitação e iniciamos o diagnóstico. Manteremos você informado sobre os próximos passos.", null, null, primeira);
            }
            if (concluido) evento(c, chamado, tecnico, "RESOLUCAO", solucao, "EM_ATENDIMENTO", "RESOLVIDO", fim);
            if ("FECHADO".equals(s.status())) evento(c, chamado, solicitante, "FECHAMENTO", "Funcionamento confirmado. Obrigado pelo atendimento.", "RESOLVIDO", "FECHADO", fim.plusMinutes(30));
            if ("AGUARDANDO_USUARIO".equals(s.status())) evento(c, chamado, tecnico, "ALTERACAO_STATUS", "Aguardamos o teste de impressão para confirmar a correção.", "EM_ATENDIMENTO", s.status(), abertura.plusMinutes(60));
            if ("CANCELADO".equals(s.status())) evento(c, chamado, solicitante, "CANCELAMENTO", "Solicitação duplicada, cancelada pelo solicitante.", "ABERTO", s.status(), abertura.plusMinutes(15));
        }
    }

    private static long categoria(Connection c, String nome) throws SQLException {
        try (var p = c.prepareStatement("SELECT id FROM categoria WHERE nome=?")) {
            p.setString(1, nome); try (var r = p.executeQuery()) { if (!r.next()) throw new SQLException("Categoria demonstrativa ausente: " + nome); return r.getLong(1); }
        }
    }
    private static long id(Connection c, String sql) throws SQLException {
        try (var p = c.createStatement(); var r = p.executeQuery(sql)) { if (!r.next()) throw new SQLException("Referência demonstrativa ausente"); return r.getLong(1); }
    }
    // Mesmo binding de LocalDateTime usado pelo Hibernate com jdbc.time_zone=UTC.
    private static void data(PreparedStatement p, int coluna, LocalDateTime valor) throws SQLException {
        if (valor == null) p.setNull(coluna, Types.TIMESTAMP);
        else p.setTimestamp(coluna, Timestamp.valueOf(valor), Calendar.getInstance(TimeZone.getTimeZone("UTC")));
    }
    private static void evento(Connection c, long chamado, long autor, String tipo, String texto, String antes, String depois, LocalDateTime quando) throws SQLException {
        try (var p = c.prepareStatement("INSERT INTO historico (chamado_id,autor_id,tipo_evento,visibilidade,conteudo,valor_anterior,valor_novo,criado_em) VALUES (?,?,?,'PUBLICO',?,?,?,?)")) {
            p.setLong(1, chamado); p.setLong(2, autor); p.setString(3, tipo); p.setString(4, texto);
            p.setString(5, antes); p.setString(6, depois); data(p, 7, quando); p.executeUpdate();
        }
    }
}
