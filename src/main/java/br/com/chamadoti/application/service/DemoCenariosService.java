package br.com.chamadoti.application.service;

import br.com.chamadoti.infrastructure.persistence.entity.HistoricoEntity;
import br.com.chamadoti.infrastructure.persistence.repository.ChamadoJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("demo & !prod")
@Transactional
@PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
public class DemoCenariosService {
    public record Resultado(LocalDateTime referencia, int renovados, int ignorados) {}
    private final EntityManager em;
    private final ChamadoJpaRepository chamados;
    private final Clock clock;
    public DemoCenariosService(EntityManager em,ChamadoJpaRepository chamados,Clock clock) {
        this.em=em;this.chamados=chamados;this.clock=clock;
    }
    public Resultado renovar() {
        var agora=LocalDateTime.now(clock).withNano(0);
        // Ordem fixa e locks transacionais serializam duas renovações concorrentes.
        var registros=em.unwrap(org.hibernate.Session.class).doReturningWork(conexao->{
            var lista=new ArrayList<Registro>();
            try(var s=conexao.createStatement();var r=s.executeQuery("""
                select chamado_id,referencia_em,versao_esperada,ultimo_historico_id,quantidade_historico
                from demo_cenario order by chamado_id for update
                """)) {
                while(r.next())lista.add(new Registro(r.getLong(1),r.getTimestamp(2,utc()).toLocalDateTime(),
                    r.getLong(3),r.getLong(4),r.getLong(5)));
            }
            return lista;
        });
        int renovados=0,ignorados=0;
        for(var registro:registros) {
            long id=registro.id();var referencia=registro.referencia();
            var c=chamados.buscarParaAtualizar(id).orElseThrow();
            var historico=em.createQuery("select h from HistoricoEntity h where h.chamadoId=:id order by h.id",HistoricoEntity.class)
                    .setParameter("id",id).getResultList();
            long ultimo=historico.isEmpty()?0:historico.getLast().id;
            if(c.versao!=registro.versao() || ultimo!=registro.ultimoHistorico()
                    || historico.size()!=registro.quantidadeHistorico()
                    || historico.stream().anyMatch(h->h.criadoEm.isAfter(referencia))) {
                ignorados++;continue; // não restaura nem sobrescreve cenários editados pelo usuário
            }
            var deslocamento=Duration.between(referencia,agora);
            c.abertoEm=mover(c.abertoEm,deslocamento);
            c.primeiraRespostaEm=mover(c.primeiraRespostaEm,deslocamento);
            c.limitePrimeiraResposta=mover(c.limitePrimeiraResposta,deslocamento);
            c.limiteResolucao=mover(c.limiteResolucao,deslocamento);
            c.resolvidoEm=mover(c.resolvidoEm,deslocamento);
            c.fechadoEm=mover(c.fechadoEm,deslocamento);
            c.canceladoEm=mover(c.canceladoEm,deslocamento);
            for(var h:historico)h.criadoEm=mover(h.criadoEm,deslocamento);
            em.flush();
            em.unwrap(org.hibernate.Session.class).doWork(conexao->{
                try(var s=conexao.prepareStatement("update demo_cenario set referencia_em=?,versao_esperada=? where chamado_id=?")) {
                    s.setTimestamp(1,Timestamp.valueOf(agora),utc());s.setLong(2,c.versao);s.setLong(3,id);s.executeUpdate();
                }
            });
            renovados++;
        }
        return new Resultado(agora,renovados,ignorados);
    }
    private static LocalDateTime mover(LocalDateTime data,Duration deslocamento) {
        return data==null?null:data.plus(deslocamento);
    }
    private record Registro(long id,LocalDateTime referencia,long versao,long ultimoHistorico,long quantidadeHistorico) {}
    private static Calendar utc(){return Calendar.getInstance(TimeZone.getTimeZone("UTC"));}
}
