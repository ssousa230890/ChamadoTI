package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.ExperienciaDto;
import br.com.chamadoti.infrastructure.persistence.specification.ChamadoSpecifications;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import jakarta.persistence.EntityManager;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
@PreAuthorize("isAuthenticated() and @identidadeAtual.valida()")
public class ExperienciaService {
    private final EntityManager em;
    private final IdentidadeAtual identidade;
    public ExperienciaService(EntityManager em,IdentidadeAtual identidade) {this.em=em;this.identidade=identidade;}

    /** Uma única consulta, projeção enxuta e escopo do solicitante aplicado antes do limite. */
    public List<ExperienciaDto.Resultado> buscar(String texto) {
        if(texto==null||texto.strip().length()<2)return List.of();
        var operador=identidade.autenticacao();
        var q=em.createNativeQuery("""
            select tipo,id,referencia,titulo,contexto from (
              select 'CHAMADO' as tipo,c.id,c.protocolo as referencia,c.titulo,u.nome as contexto,
                case when lower(c.protocolo)=:exato then 0 else 1 end as relevancia
              from chamado c join usuario u on u.id=c.solicitante_id
              where (:equipe=true or c.solicitante_id=:dono) and
                (lower(c.protocolo) like :termo escape '\\' or lower(c.titulo) like :termo escape '\\'
                 or lower(u.nome) like :termo escape '\\')
              union all
              select 'ARTIGO',a.id,'KB',a.titulo,cat.nome,2
              from artigo a join categoria cat on cat.id=a.categoria_id
              where a.publicado=true and (lower(a.titulo) like :termo escape '\\' or lower(a.conteudo) like :termo escape '\\')
            ) resultados order by relevancia,id desc
            """).setParameter("exato",texto.strip().toLowerCase(Locale.ROOT))
                .setParameter("termo",ChamadoSpecifications.like(texto)).setParameter("equipe",!operador.getPerfil().equals("SOLICITANTE"))
                .setParameter("dono",operador.getId()).setMaxResults(12);
        @SuppressWarnings("unchecked") List<Object[]> linhas=q.getResultList();
        return List.copyOf(linhas.stream().map(r->new ExperienciaDto.Resultado((String)r[0],((Number)r[1]).longValue(),(String)r[2],(String)r[3],(String)r[4])).toList());
    }

    /** Sugestão determinística por categoria e até cinco termos, sem serviço externo ou envio de dados. */
    public List<ExperienciaDto.Sugestao> sugerir(Long categoriaId,String texto) {
        var termos=Arrays.stream(Objects.toString(texto,"").toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(t->t.length()>=4).filter(t->!Set.of("para","como","este","esta","isso","após","mais","pelo","pela").contains(t)).distinct().limit(5).toList();
        if(categoriaId==null&&termos.isEmpty())return List.of();
        var condicoes=new ArrayList<String>();if(categoriaId!=null)condicoes.add("a.categoriaId=:categoria");
        for(int i=0;i<termos.size();i++)condicoes.add("(lower(a.titulo) like :t"+i+" escape '\\' or lower(a.conteudo) like :t"+i+" escape '\\')");
        String ordem=categoriaId==null?"a.atualizadoEm desc,a.id desc":"case when a.categoriaId=:categoria then 0 else 1 end,a.atualizadoEm desc,a.id desc";
        var q=em.createQuery("select a.id,a.titulo,substring(a.conteudo,1,180) from ArtigoEntity a where a.publicado=true and ("
                +String.join(" or ",condicoes)+") order by "+ordem,Object[].class).setMaxResults(3);
        if(categoriaId!=null)q.setParameter("categoria",categoriaId);
        for(int i=0;i<termos.size();i++)q.setParameter("t"+i,ChamadoSpecifications.like(termos.get(i)));
        return List.copyOf(q.getResultList().stream().map(r->new ExperienciaDto.Sugestao((Long)r[0],(String)r[1],(String)r[2])).toList());
    }
}
