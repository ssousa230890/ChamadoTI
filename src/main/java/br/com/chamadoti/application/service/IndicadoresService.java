package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.IndicadoresDto.*;
import br.com.chamadoti.domain.chamado.CicloVidaChamado;
import br.com.chamadoti.domain.chamado.Prioridade;
import br.com.chamadoti.domain.chamado.StatusChamado;
import br.com.chamadoti.domain.exception.RegraNegocioException;
import br.com.chamadoti.domain.sla.MetricasAtendimento;
import static br.com.chamadoti.domain.sla.MetricasAtendimento.*;
import jakarta.persistence.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

/** Agregação em Java sobre projeções JPQL: sem funções de data específicas de H2/PostgreSQL. */
@Service @Transactional(readOnly=true)
@PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
public class IndicadoresService {
    private final EntityManager em;
    private final Clock clock;
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private record Intervalo(LocalDateTime inicio, LocalDateTime fim) {
        boolean contem(LocalDateTime data) { return MetricasAtendimento.contem(inicio, fim, data); }
    }
    private record Linha(StatusChamado status, Prioridade prioridade, LocalDateTime abertura,
            LocalDateTime resposta, LocalDateTime resolucao, LocalDateTime limiteResposta,
            LocalDateTime limiteResolucao, Long categoriaId, String categoria, Long tecnicoId,
            LocalDateTime atendimento) {
        boolean ativo() { return !CicloVidaChamado.encerrado(status); }
    }
    public IndicadoresService(EntityManager em, Clock clock) { this.em=em; this.clock=clock; }

    public Painel calcular(String periodo, Long categoriaId, Long tecnicoId, LocalDateTime inicio, LocalDateTime fim) {
        var agora = LocalDateTime.now(clock);
        String codigo = periodo == null ? "30D" : periodo.toUpperCase(Locale.ROOT);
        if (inicio != null || (fim != null && !codigo.equals("TODOS"))) codigo = "PERSONALIZADO";
        LocalDateTime ate = fim == null ? agora : fim;
        if (ate.isAfter(agora.plusSeconds(1))) throw new RegraNegocioException("O fim não pode estar no futuro.");
        LocalDateTime desde = inicio;
        if (desde == null) desde = switch (codigo) {
            case "HOJE" -> ate.toLocalDate().atStartOfDay();
            case "7D" -> ate.toLocalDate().minusDays(6).atStartOfDay();
            case "30D", "PERSONALIZADO" -> ate.toLocalDate().minusDays(29).atStartOfDay();
            case "90D" -> ate.toLocalDate().minusDays(89).atStartOfDay();
            case "MES_ATUAL" -> ate.toLocalDate().withDayOfMonth(1).atStartOfDay();
            case "ANO_ATUAL" -> ate.toLocalDate().withDayOfYear(1).atStartOfDay();
            case "TODOS" -> {
                var minimo = em.createQuery("select min(c.abertoEm) from ChamadoEntity c", LocalDateTime.class).getSingleResult();
                yield minimo == null ? ate.toLocalDate().minusDays(29).atStartOfDay() : minimo.toLocalDate().atStartOfDay();
            }
            default -> throw new RegraNegocioException("Período inválido. Use HOJE, 7D, 30D, 90D, MES_ATUAL, ANO_ATUAL ou TODOS.");
        };
        if (!desde.isBefore(ate)) throw new RegraNegocioException("O início deve ser anterior ao fim.");
        var intervalo = new Intervalo(desde, ate);
        var duracao = Duration.between(desde, ate);
        var anterior = new Intervalo(desde.minus(duracao), desde);
        boolean comparar = !codigo.equals("TODOS");
        var atual = new Acumulador(intervalo, agora);
        var passado = new Acumulador(anterior, agora);
        // Séries respeitam o intervalo; janelas limitadas evitam milhares de pontos em 'Tudo'.
        var inicioDia = desde.toLocalDate().isAfter(ate.toLocalDate().minusDays(29)) ? desde.toLocalDate() : ate.toLocalDate().minusDays(29);
        var inicioMes = YearMonth.from(ate).minusMonths(11);
        var dias = new TreeMap<LocalDate,long[]>();
        for (var d=inicioDia; !d.isAfter(ate.toLocalDate()); d=d.plusDays(1)) dias.put(d,new long[2]);
        var meses = new TreeMap<YearMonth,long[]>();
        for (var m=inicioMes; !m.isAfter(YearMonth.from(ate)); m=m.plusMonths(1)) meses.put(m,new long[4]);
        var ranking = tecnicos(tecnicoId);
        String filtros=(categoriaId==null?"":" and c.categoria.id=:categoria")+(tecnicoId==null?"":" and t.id=:tecnico");
        var q=em.createQuery("""
                select c.status,c.prioridade,c.abertoEm,c.primeiraRespostaEm,c.resolvidoEm,
                c.limitePrimeiraResposta,c.limiteResolucao,c.categoria.id,c.categoria.nome,t.id,
                (select min(h.criadoEm) from HistoricoEntity h where h.chamadoId=c.id
                  and h.tipoEvento in ('STATUS','ATRIBUICAO') and h.valorNovo='EM_ATENDIMENTO')
                from ChamadoEntity c left join c.tecnico t where c.abertoEm < :fim
                """+filtros,Object[].class).setParameter("fim",ate);
        if(categoriaId!=null)q.setParameter("categoria",categoriaId);
        if(tecnicoId!=null)q.setParameter("tecnico",tecnicoId);
        try (var linhas=q.getResultStream()) {
            linhas.forEach(r->{
                var l=new Linha((StatusChamado)r[0],(Prioridade)r[1],(LocalDateTime)r[2],(LocalDateTime)r[3],
                        (LocalDateTime)r[4],(LocalDateTime)r[5],(LocalDateTime)r[6],(Long)r[7],(String)r[8],(Long)r[9],(LocalDateTime)r[10]);
                atual.adicionar(l); if(comparar)passado.adicionar(l);
                if(intervalo.contem(l.abertura)) {
                    var d=dias.get(l.abertura.toLocalDate());if(d!=null)d[0]++;
                    var m=meses.get(YearMonth.from(l.abertura));if(m!=null)m[0]++;
                }
                if(l.status!=StatusChamado.CANCELADO && intervalo.contem(l.resolucao)) {
                    var d=dias.get(l.resolucao.toLocalDate());if(d!=null)d[1]++;
                    var m=meses.get(YearMonth.from(l.resolucao));if(m!=null){m[1]++;m[2]++;if(avaliar(l.status,l.abertura,l.limiteResolucao,l.resolucao,agora).cumprida())m[3]++;}
                }
                var t=ranking.get(l.tecnicoId);
                if(t!=null){
                    if(l.status==StatusChamado.EM_ATENDIMENTO)t.carga++;
                    if(l.status!=StatusChamado.CANCELADO && intervalo.contem(l.resolucao)) {
                        t.resolvidos++;t.mttr.accept(minutos(l.abertura,l.resolucao));if(avaliar(l.status,l.abertura,l.limiteResolucao,l.resolucao,agora).cumprida())t.cumpridos++;
                    }
                }
            });
        }
        var metricas=atual.metricas();
        var metricasAnteriores=comparar?passado.metricas():null;
        var variacoes=new LinkedHashMap<String,Double>();
        if(comparar){
            variacoes.put("total",variacao((double)metricas.total(),(double)metricasAnteriores.total()));
            variacoes.put("abertos",variacao((double)metricas.abertos(),(double)metricasAnteriores.abertos()));
            variacoes.put("emAtendimento",variacao((double)metricas.emAtendimento(),(double)metricasAnteriores.emAtendimento()));
            variacoes.put("criticos",variacao((double)metricas.criticos(),(double)metricasAnteriores.criticos()));
            variacoes.put("slaGlobalPercentual",metricas.slaGlobalPercentual()==null||metricasAnteriores.slaGlobalPercentual()==null?null:metricas.slaGlobalPercentual()-metricasAnteriores.slaGlobalPercentual());
            variacoes.put("mttrMinutos",variacao(metricas.mttrMinutos(),metricasAnteriores.mttrMinutos()));
            variacoes.put("frtMinutos",variacao(metricas.frtMinutos(),metricasAnteriores.frtMinutos()));
        }
        var categorias=atual.categorias.entrySet().stream().map(e->new Categoria(e.getKey(),atual.nomesCategorias.get(e.getKey()),e.getValue()[0],percentual(e.getValue()[0],metricas.total()),e.getValue()[1],e.getValue()[2],e.getValue()[3]))
                .sorted(Comparator.comparingLong(Categoria::total).reversed().thenComparing(Categoria::nome)).toList();
        var tecnicos=ranking.values().stream().map(TecnicoAcumulado::dto)
                .sorted(Comparator.comparingLong(Tecnico::resolvidos).reversed().thenComparing(t->t.mttrMinutos()==null?Double.MAX_VALUE:t.mttrMinutos()).thenComparing(Tecnico::nome)).toList();
        return new Painel(codigo,desde,ate,comparar?anterior.inicio:null,comparar?anterior.fim:null,inicioDia,inicioMes.atDay(1),metricas,metricasAnteriores,
                Collections.unmodifiableMap(variacoes),List.copyOf(dias.entrySet().stream().map(e->new Dia(e.getKey(),e.getKey().format(DateTimeFormatter.ofPattern("dd/MM")),e.getValue()[0],e.getValue()[1])).toList()),
                List.copyOf(meses.entrySet().stream().map(e->new Mes(e.getKey(),e.getKey().format(DateTimeFormatter.ofPattern("MMM/yy",PT_BR)),e.getValue()[0],e.getValue()[1],e.getValue()[2],e.getValue()[3],percentual(e.getValue()[3],e.getValue()[2]))).toList()),
                List.copyOf(categorias),Collections.unmodifiableMap(atual.status),Collections.unmodifiableMap(atual.prioridades),
                List.copyOf(Arrays.stream(Prioridade.values()).map(p->{var v=atual.slaPrioridade.get(p);return new SlaPrioridade(p,v[0],v[1],v[2],v[3]);}).toList()),List.copyOf(tecnicos),atual.detalhes(),
                "Volume, estados e SLA: chamados abertos no intervalo [início, fim). Estados atuais, não fotografias históricas. Abertos inclui triagem, atendimento e espera. Críticos gerenciais: ALTA e CRITICA ativos. SLA global e por prioridade: metas de resposta pública e resolução concluídas ou já vencidas; percentual = cumpridas / (cumpridas + violadas). Metas futuras pendentes não entram no percentual; em risco é subconjunto de pendentes. No gráfico, noPrazo significa metas cumpridas, não pendentes futuras. Violações e alertas contam chamados ativos uma vez. MTTR e ranking: resoluções ocorridas no intervalo, inclusive chamados abertos antes dele. FRT: primeiro início de atendimento registrado no histórico, ocorrido no intervalo. Carga ativa do ranking: atendimento atual, independentemente da abertura. Cancelados não entram nos SLAs, MTTR ou FRT. Encerrados sem data da meta: não aplicável. Sem amostra: null. Comparação: intervalo anterior com a mesma duração; SLA varia em pontos percentuais. Séries: até 30 dias e 12 meses dentro do intervalo. SLA mensal e ranking: somente resoluções concluídas, explicitamente separados do SLA global. Horários no fuso configurado do servidor.");
    }

    private Map<Long,TecnicoAcumulado> tecnicos(Long filtro) {
        var q=em.createQuery("select u.id,u.nome,u.especialidade from UsuarioEntity u where u.perfil='TECNICO'"+(filtro==null?"":" and u.id=:id"),Object[].class);
        if(filtro!=null)q.setParameter("id",filtro);
        return q.getResultList().stream().collect(Collectors.toMap(r->(Long)r[0],r->new TecnicoAcumulado((Long)r[0],(String)r[1],(String)r[2])));
    }
    private static final class TecnicoAcumulado {
        final long id;final String nome,especialidade;long resolvidos,carga,cumpridos;
        final DoubleSummaryStatistics mttr=new DoubleSummaryStatistics();
        TecnicoAcumulado(long id,String nome,String especialidade){this.id=id;this.nome=nome;this.especialidade=especialidade;}
        Tecnico dto(){
            String iniciais=Arrays.stream(nome.strip().split("\\s+")).filter(s->!s.isBlank()).limit(2).map(s->s.substring(0,s.offsetByCodePoints(0,1))).collect(Collectors.joining()).toUpperCase(PT_BR);
            Double media=media(mttr);return new Tecnico(id,nome,especialidade,iniciais,resolvidos,carga,media,formatar(media),percentual(cumpridos,resolvidos),resolvidos);
        }
    }
    private static final class Acumulador {
        final Intervalo janela;final LocalDateTime agora;
        final EnumMap<StatusChamado,Long> status=new EnumMap<>(StatusChamado.class);
        final EnumMap<Prioridade,Long> prioridades=new EnumMap<>(Prioridade.class);
        final EnumMap<Prioridade,long[]> slaPrioridade=new EnumMap<>(Prioridade.class);
        final Map<Long,long[]> categorias=new HashMap<>();final Map<Long,String> nomesCategorias=new HashMap<>();
        final DoubleSummaryStatistics mttr=new DoubleSummaryStatistics(),frt=new DoubleSummaryStatistics();
        long total,abertos,atendimentos,criticos,avaliados,cumpridos,violados,proximos;
        long respostasAvaliadas,respostasCumpridas,resolucoesAvaliadas,resolucoesCumpridas,resolvidosSemData;
        Acumulador(Intervalo janela,LocalDateTime agora){this.janela=janela;this.agora=agora;for(var s:StatusChamado.values())status.put(s,0L);for(var p:Prioridade.values()){prioridades.put(p,0L);slaPrioridade.put(p,new long[4]);}}
        void adicionar(Linha l){
            boolean cancelado=l.status==StatusChamado.CANCELADO;
            acumularTempo(mttr,l.status,l.abertura,l.resolucao,janela.inicio,janela.fim);
            acumularTempo(frt,l.status,l.abertura,l.atendimento,janela.inicio,janela.fim);
            if(!janela.contem(l.abertura))return;
            total++;status.merge(l.status,1L,Long::sum);prioridades.merge(l.prioridade,1L,Long::sum);
            var cat=categorias.computeIfAbsent(l.categoriaId,k->new long[4]);cat[0]++;nomesCategorias.put(l.categoriaId,l.categoria);
            if(l.ativo()){abertos++;cat[1]++;if(critico(l.status,l.prioridade))criticos++;}
            if(l.status==StatusChamado.EM_ATENDIMENTO)atendimentos++;
            if(cancelado)return;
            if(l.resolucao==null && (l.status==StatusChamado.RESOLVIDO || l.status==StatusChamado.FECHADO))resolvidosSemData++;
            var resposta=avaliar(l.status,l.abertura,l.limiteResposta,l.resposta,agora);
            var resolucao=avaliar(l.status,l.abertura,l.limiteResolucao,l.resolucao,agora);
            if(resposta.avaliada()){respostasAvaliadas++;if(resposta.cumprida())respostasCumpridas++;}
            if(resolucao.avaliada()){resolucoesAvaliadas++;if(resolucao.cumprida())resolucoesCumpridas++;}
            var v=slaPrioridade.get(l.prioridade);
            for(var meta:List.of(resposta,resolucao)){
                if(meta.avaliada()){avaliados++;cat[2]++;}
                if(meta.cumprida()){cumpridos++;cat[3]++;v[0]++;}
                if(meta.violada())v[1]++;
                if(meta.pendente())v[2]++;
                if(meta.emRisco())v[3]++;
            }
            if(l.ativo()){
                if(resposta.violada()||resolucao.violada())violados++;
                else if(resposta.emRisco()||resolucao.emRisco())proximos++;
            }
        }
        DetalhesSla detalhes(){return new DetalhesSla(respostasAvaliadas,respostasCumpridas,resolucoesAvaliadas,resolucoesCumpridas,resolvidosSemData);}
        Metricas metricas(){return new Metricas(total,abertos,atendimentos,criticos,avaliados,cumpridos,percentual(cumpridos,avaliados),violados,proximos,media(mttr),formatar(media(mttr)),mttr.getCount(),media(frt),formatar(media(frt)),frt.getCount());}
    }
    private static Double variacao(Double atual,Double anterior){
        if(atual==null||anterior==null)return null;
        if(anterior==0)return atual==0?0.0:null;
        return 100.0*(atual-anterior)/anterior;
    }
    public static String formatar(Double minutos){if(minutos==null)return "Sem amostra";long n=Math.round(minutos);return n<60?n+" min":"%dh %02dm".formatted(n/60,n%60);}
}
