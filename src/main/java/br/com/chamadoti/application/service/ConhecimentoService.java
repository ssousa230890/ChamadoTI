package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.domain.exception.*;
import br.com.chamadoti.infrastructure.persistence.entity.ArtigoEntity;
import br.com.chamadoti.infrastructure.persistence.repository.*;
import br.com.chamadoti.infrastructure.persistence.specification.ChamadoSpecifications;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.*;

@Service @Transactional
@PreAuthorize("isAuthenticated() and @identidadeAtual.valida()")
public class ConhecimentoService {
    private final ArtigoJpaRepository artigos;private final CategoriaJpaRepository categorias;
    private final ChamadoJpaRepository chamados;private final IdentidadeAtual identidade;private final Clock clock;
    public ConhecimentoService(ArtigoJpaRepository artigos,CategoriaJpaRepository categorias,ChamadoJpaRepository chamados,IdentidadeAtual identidade,Clock clock){this.artigos=artigos;this.categorias=categorias;this.chamados=chamados;this.identidade=identidade;this.clock=clock;}
    @Transactional(readOnly=true)
    public Page<ItsmDto.Artigo> pesquisar(String texto,Long categoriaId,Pageable pagina){boolean equipe=!identidade.autenticacao().getPerfil().equals("SOLICITANTE");
        return artigos.findAll((r,q,b)->{var p=new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if(!equipe)p.add(b.isTrue(r.get("publicado")));if(categoriaId!=null)p.add(b.equal(r.get("categoriaId"),categoriaId));
            if(texto!=null&&!texto.isBlank())p.add(b.or(b.like(b.lower(r.get("titulo")),ChamadoSpecifications.like(texto),'\\'),b.like(b.lower(r.get("conteudo")),ChamadoSpecifications.like(texto),'\\')));
            return b.and(p.toArray(jakarta.persistence.criteria.Predicate[]::new));},ChamadoService.pagina(pagina,false)).map(this::dto);
    }
    @Transactional(readOnly=true) public ItsmDto.Artigo buscar(long id){var a=obter(id);if(!a.publicado&&identidade.autenticacao().getPerfil().equals("SOLICITANTE"))throw new RecursoNaoEncontradoException("Artigo não encontrado.");return dto(a);}
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Artigo criar(ItsmDto.ArtigoEntrada entrada){var a=new ArtigoEntity();a.autorId=identidade.autenticacao().getId();preencher(a,entrada);return dto(artigos.saveAndFlush(a));}
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Artigo atualizar(long id,ItsmDto.ArtigoEntrada entrada){var a=obter(id);preencher(a,entrada);return dto(a);}
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public void remover(long id){obter(id);if(chamados.count((r,q,b)->b.equal(r.get("artigoSolucaoId"),id))>0)throw new RegraNegocioException("Artigo vinculado a chamado não pode ser excluído. Despublique-o.");artigos.deleteById(id);}
    private void preencher(ArtigoEntity a,ItsmDto.ArtigoEntrada e){
        var c=categorias.findById(e.categoriaId()).filter(x->x.ativa).orElseThrow(()->new RegraNegocioException("Selecione uma categoria ativa."));
        a.categoriaId=c.id;a.titulo=e.titulo().strip();a.conteudo=e.conteudo().strip();a.publicado=e.publicado();a.atualizadoEm=LocalDateTime.now(clock);
    }
    private ArtigoEntity obter(long id){return artigos.findById(id).orElseThrow(()->new RecursoNaoEncontradoException("Artigo não encontrado."));}
    private ItsmDto.Artigo dto(ArtigoEntity a){return new ItsmDto.Artigo(a.id,a.categoriaId,a.titulo,a.conteudo,a.publicado,a.autorId,a.atualizadoEm);}
}
