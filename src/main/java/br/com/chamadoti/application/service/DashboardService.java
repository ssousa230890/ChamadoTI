package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.*;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import static br.com.chamadoti.domain.sla.MetricasAtendimento.percentual;

/** Adaptador de compatibilidade: todas as consultas e regras pertencem a IndicadoresService. */
@Deprecated(since="1.0.0", forRemoval=false)
@Service @Transactional(readOnly=true)
@PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
public class DashboardService {
    private final IndicadoresService indicadores;
    public DashboardService(IndicadoresService indicadores){this.indicadores=indicadores;}
    public ItsmDto.Dashboard calcular(LocalDateTime inicio,LocalDateTime fim){
        return resumo(indicadores.calcular("30D",null,null,inicio,fim));
    }
    public ExperienciaDto.Painel painel(LocalDateTime inicio,LocalDateTime fim,Long categoriaId,Long tecnicoId,boolean todos){
        var p=indicadores.calcular(todos?"TODOS":"30D",categoriaId,tecnicoId,todos?null:inicio,fim);
        // As series legadas seguem os mesmos limites publicados pelo endpoint atual.
        boolean mensal=java.time.Duration.between(p.inicio(),p.fim()).toDays()>90;
        List<ExperienciaDto.Ponto> serie=mensal
            ? p.evolucaoMensal().stream().map(m->new ExperienciaDto.Ponto(m.mes().atDay(1),m.abertos(),m.resolvidos())).toList()
            : p.evolucaoDiaria().stream().map(d->new ExperienciaDto.Ponto(d.data(),d.abertos(),d.resolvidos())).toList();
        return new ExperienciaDto.Painel(resumo(p),serie,
            p.slaPorPrioridade().stream().filter(s->s.noPrazo()+s.violados()>0)
                .map(s->new ExperienciaDto.Desempenho(s.prioridade().name(),s.noPrazo()+s.violados(),s.noPrazo(),percentual(s.noPrazo(),s.noPrazo()+s.violados()))).toList(),
            p.categorias().stream().filter(c->c.slaAvaliados()>0)
                .map(c->new ExperienciaDto.Desempenho(c.nome(),c.slaAvaliados(),c.slaCumpridos(),percentual(c.slaCumpridos(),c.slaAvaliados()))).toList(),
            p.variacoes().get("total"),p.kpis().proximosVencimento(),mensal?"MES":"DIA");
    }
    private ItsmDto.Dashboard resumo(IndicadoresDto.Painel p){
        var k=p.kpis();var s=p.detalhesSla();
        return new ItsmDto.Dashboard(p.inicio(),p.fim(),k.total(),p.porStatus(),k.criticos(),
            k.resolucoesAvaliadas(),s.resolvidosSemData(),k.mttrMinutos(),s.respostasAvaliadas(),
            percentual(s.respostasCumpridas(),s.respostasAvaliadas()),s.resolucoesAvaliadas(),
            percentual(s.resolucoesCumpridas(),s.resolucoesAvaliadas()),k.violados(),
            k.slaAvaliados(),k.slaCumpridos(),k.slaGlobalPercentual(),k.frtMinutos(),k.frtAvaliados(),p.metodologia());
    }
}
