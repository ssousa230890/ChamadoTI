package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.domain.exception.RegraNegocioException;
import br.com.chamadoti.infrastructure.persistence.repository.ChamadoJpaRepository;
import br.com.chamadoti.infrastructure.persistence.specification.ChamadoSpecifications;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
@PreAuthorize("isAuthenticated() and @identidadeAtual.valida()")
public class RelatorioService {
    private final ChamadoJpaRepository chamados;private final IdentidadeAtual identidade;
    public RelatorioService(ChamadoJpaRepository chamados,IdentidadeAtual identidade){this.chamados=chamados;this.identidade=identidade;}
    public byte[] exportar(ItsmDto.Filtro filtro){
        var u=identidade.autenticacao();var spec=ChamadoSpecifications.filtrar(filtro,u.getPerfil().equals("SOLICITANTE")?u.getId():null);
        var registros=chamados.findAll(spec,PageRequest.of(0,10000,Sort.by("id").descending()));
        if(registros.getTotalElements()>10000)throw new RegraNegocioException("Refine os filtros: o relatório permite até 10.000 chamados por exportação.");
        var csv=new StringBuilder("\uFEFF");
        linha(csv,"Protocolo","Título","Solicitante","Técnico","Categoria","Tipo","Status","Prioridade","Abertura","Prazo de resposta","Prazo de resolução","Resolvido em");
        for(var c:registros){linha(csv,c.protocolo,c.titulo,c.solicitante.getNome(),c.tecnico==null?"":c.tecnico.getNome(),
                org.hibernate.Hibernate.unproxy(c.categoria,br.com.chamadoti.infrastructure.persistence.entity.CategoriaEntity.class).nome,
                c.tipo,c.status,c.prioridade,c.abertoEm,c.limitePrimeiraResposta,c.limiteResolucao,c.resolvidoEm);}
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static void linha(StringBuilder destino,Object... valores){destino.append(String.join(";",Arrays.stream(valores).map(RelatorioService::celula).toList())).append("\r\n");}
    // Evita execução de fórmulas ao abrir conteúdo não confiável no Excel.
    static String celula(Object valor){String s=valor==null?"":valor.toString();String limpo=s.stripLeading();
        if(!limpo.isEmpty()&&"=+-@".indexOf(limpo.charAt(0))>=0||s.startsWith("\t")||s.startsWith("\r"))s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
}
