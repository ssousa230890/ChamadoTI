package db.showcase;

import java.sql.*;
import java.time.*;
import java.util.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Complementa V4 com nove cenários; não altera os registros anteriores. */
public class V5__historico_e_equipe_demonstracao extends BaseJavaMigration {
    private record Caso(String titulo,String descricao,String categoria,String prioridade,int meses,int dias,int minutosResolucao,String tecnico,boolean ativo) {}
    @Override public void migrate(Context context) throws Exception {
        var c=context.getConnection();
        var agora=LocalDateTime.now(ZoneId.of(context.getConfiguration().getPlaceholders().getOrDefault("demo-zone","America/Sao_Paulo"))).withNano(0);
        criarTecnico(c,"Camila Sousa","camila@chamadoti.local","Redes e infraestrutura");
        criarTecnico(c,"Rafael Lima","rafael@chamadoti.local","Sistemas e aplicações");
        long solicitante=referencia(c,"SELECT id FROM usuario WHERE email=?","solicitante@chamadoti.local");
        var casos=List.of(
            new Caso("Reorganizar pontos de rede da biblioteca","Após a mudança das mesas, dois terminais ficaram sem conectividade. Cabeamento e identificação dos pontos precisam ser revisados.","Redes","MEDIA",6,0,185,"camila@chamadoti.local",false),
            new Caso("Atualização do aplicativo de patrimônio","A versão instalada não aceita o novo formato de inventário. Atualizar com cópia de segurança e validar a importação.","Software","ALTA",5,0,540,"rafael@chamadoti.local",false),
            new Caso("Falha no scanner da secretaria","O alimentador trava ao digitalizar documentos em lote. Limpeza e testes com o driver homologado foram solicitados.","Hardware","MEDIA",4,0,110,"rafael@chamadoti.local",false),
            new Caso("Instabilidade no Wi-Fi do auditório","A conexão apresenta quedas com o auditório cheio. Avaliar canais e capacidade dos pontos de acesso antes do próximo evento.","Redes","ALTA",3,0,215,"camila@chamadoti.local",false),
            new Caso("Configurar estação para acessibilidade","Configurar leitor de tela e atalhos de navegação na estação de atendimento ao público, com validação acompanhada.","Geral","BAIXA",2,0,80,"rafael@chamadoti.local",false),
            new Caso("Certificado da VPN próximo da expiração","Renovar o certificado do acesso remoto e validar a conexão com autenticação institucional antes da expiração.","Redes","ALTA",1,0,65,"camila@chamadoti.local",false),
            new Caso("Portal de notas não gera relatório","O processamento do relatório termina sem disponibilizar o arquivo. A coordenação aguarda os dados para reunião.","Software","ALTA",0,5,525,"rafael@chamadoti.local",false),
            new Caso("Restaurar conexão da sala de pesquisa","A estação não recebe endereço IP após manutenção do ponto de rede. Conferir VLAN e autorização da porta do switch.","Redes","MEDIA",0,2,95,"camila@chamadoti.local",false),
            new Caso("Revisar ponto de acesso da sala 105","Os usuários relatam sinal fraco próximo às últimas fileiras. Realizar medição de cobertura e ajustar a posição do ponto de acesso.","Redes","BAIXA",0,0,0,"camila@chamadoti.local",true)
        );
        for(var caso:casos){
            long id=referencia(c,"SELECT nextval('chamado_id_seq')",null);
            long tecnico=referencia(c,"SELECT id FROM usuario WHERE email=? AND perfil='TECNICO'",caso.tecnico);
            long categoria=referencia(c,"SELECT id FROM categoria WHERE nome=?",caso.categoria);
            long artigo=referencia(c,"SELECT min(id) FROM artigo WHERE categoria_id="+categoria+" AND publicado=TRUE",null);
            int resposta,resolucao;
            try(var p=c.prepareStatement("SELECT primeira_resposta_minutos,resolucao_minutos FROM regra_sla WHERE categoria_id=? AND prioridade=?")){
                p.setLong(1,categoria);p.setString(2,caso.prioridade);
                try(var r=p.executeQuery()){r.next();resposta=r.getInt(1);resolucao=r.getInt(2);}
            }
            var abertura=caso.ativo?agora.minusMinutes(120):agora.minusMonths(caso.meses).minusDays(caso.dias).withHour(8).withMinute(10);
            int frt=caso.categoria.equals("Software")?18:caso.categoria.equals("Redes")?9:12;
            var fim=caso.ativo?null:abertura.plusMinutes(caso.minutosResolucao);
            String solucao=caso.ativo?null:"Diagnóstico concluído, configuração corrigida conforme artigo vinculado e funcionamento validado com a equipe solicitante.";
            try(var p=c.prepareStatement("""
                    INSERT INTO chamado (id,protocolo,solicitante_id,tecnico_id,categoria_id,artigo_solucao_id,
                    tipo,titulo,descricao,status,prioridade,impacto,urgencia,aberto_em,primeira_resposta_em,
                    limite_primeira_resposta,limite_resolucao,resolvido_em,fechado_em,solucao)
                    VALUES (?,?,?,?,?,?,'INCIDENTE',?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """)){
                p.setLong(1,id);p.setString(2,"INC-%d-%04d".formatted(abertura.getYear(),id));p.setLong(3,solicitante);p.setLong(4,tecnico);p.setLong(5,categoria);p.setObject(6,caso.ativo?null:artigo);
                p.setString(7,caso.titulo);p.setString(8,caso.descricao);p.setString(9,caso.ativo?"EM_ATENDIMENTO":"FECHADO");p.setString(10,caso.prioridade);
                p.setString(11,caso.prioridade.equals("ALTA")?"ALTO":caso.prioridade.equals("MEDIA")?"MEDIO":"BAIXO");
                p.setString(12,caso.prioridade.equals("ALTA")?"MEDIA":caso.prioridade.equals("MEDIA")?"MEDIA":"BAIXA");
                data(p,13,abertura);data(p,14,abertura.plusMinutes(frt+2));data(p,15,abertura.plusMinutes(resposta));data(p,16,abertura.plusMinutes(resolucao));
                data(p,17,fim);data(p,18,fim==null?null:fim.plusMinutes(45));p.setString(19,solucao);p.executeUpdate();
            }
            evento(c,id,solicitante,"ABERTURA",null,"ABERTO","Solicitação registrada com descrição do impacto no setor.",abertura);
            evento(c,id,tecnico,"STATUS","ABERTO","EM_TRIAGEM","Categoria, impacto e urgência conferidos.",abertura.plusMinutes(2));
            evento(c,id,tecnico,"ATRIBUICAO",null,String.valueOf(tecnico),"Responsável técnico atribuído.",abertura.plusMinutes(frt));
            evento(c,id,tecnico,"STATUS","EM_TRIAGEM","EM_ATENDIMENTO","Diagnóstico iniciado pelo técnico responsável.",abertura.plusMinutes(frt));
            evento(c,id,tecnico,"COMENTARIO",null,null,"Recebemos o chamado e estamos verificando a causa. Informaremos o resultado dos testes.",abertura.plusMinutes(frt+2));
            if(fim!=null){
                evento(c,id,tecnico,"STATUS","EM_ATENDIMENTO","RESOLVIDO",solucao,fim);
                evento(c,id,solicitante,"STATUS","RESOLVIDO","FECHADO","Teste realizado; serviço voltou a funcionar normalmente.",fim.plusMinutes(45));
            }
        }
    }
    private static void criarTecnico(Connection c,String nome,String email,String especialidade)throws SQLException{
        try(var p=c.prepareStatement("""
                INSERT INTO usuario (nome,email,senha_hash,perfil,especialidade,ativo)
                SELECT ?,?,senha_hash,'TECNICO',?,TRUE FROM usuario WHERE email='tecnico@chamadoti.local'
                AND NOT EXISTS (SELECT 1 FROM usuario WHERE email=?)
                """)){p.setString(1,nome);p.setString(2,email);p.setString(3,especialidade);p.setString(4,email);p.executeUpdate();}
    }
    private static long referencia(Connection c,String sql,String valor)throws SQLException{
        try(var p=c.prepareStatement(sql)){if(valor!=null)p.setString(1,valor);try(var r=p.executeQuery()){if(!r.next()||r.getObject(1)==null)throw new SQLException("Referência da demonstração ausente");return r.getLong(1);}}
    }
    private static void data(PreparedStatement p,int indice,LocalDateTime valor)throws SQLException{
        if(valor==null)p.setNull(indice,Types.TIMESTAMP);else p.setTimestamp(indice,Timestamp.valueOf(valor),Calendar.getInstance(TimeZone.getTimeZone("UTC")));
    }
    private static void evento(Connection c,long chamado,long autor,String tipo,String antes,String depois,String texto,LocalDateTime quando)throws SQLException{
        try(var p=c.prepareStatement("INSERT INTO historico (chamado_id,autor_id,tipo_evento,visibilidade,conteudo,valor_anterior,valor_novo,criado_em) VALUES (?,?,?,'PUBLICO',?,?,?,?)")){
            p.setLong(1,chamado);p.setLong(2,autor);p.setString(3,tipo);p.setString(4,texto);p.setString(5,antes);p.setString(6,depois);data(p,7,quando);p.executeUpdate();
        }
    }
}
