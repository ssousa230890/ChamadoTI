package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.domain.chamado.Prioridade;
import br.com.chamadoti.domain.exception.*;
import br.com.chamadoti.infrastructure.persistence.entity.*;
import br.com.chamadoti.infrastructure.persistence.repository.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

@Service @Transactional
@PreAuthorize("isAuthenticated() and @identidadeAtual.valida()")
public class CatalogoService {
    private final CategoriaJpaRepository categorias;
    private final RegraSlaJpaRepository regras;
    public CatalogoService(CategoriaJpaRepository categorias,RegraSlaJpaRepository regras){this.categorias=categorias;this.regras=regras;}
    @Transactional(readOnly=true) public List<ItsmDto.Categoria> listar(){return List.copyOf(categorias.findAll().stream().map(this::dto).toList());}
    @PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Categoria criar(ItsmDto.CategoriaEntrada entrada){
        var c=new CategoriaEntity();c.nome=entrada.nome().strip();c.descricao=entrada.descricao().strip();c.ativa=entrada.ativa();categorias.saveAndFlush(c);
        for(Prioridade p:Prioridade.values()){
            var r=new RegraSlaEntity();r.categoriaId=c.id;r.prioridade=p.name();
            r.primeiraRespostaMinutos=switch(p){case BAIXA->480;case MEDIA->240;case ALTA->60;case CRITICA->15;};
            r.resolucaoMinutos=switch(p){case BAIXA->4320;case MEDIA->1440;case ALTA->480;case CRITICA->240;};regras.save(r);
        }return dto(c);
    }
    @PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Categoria atualizar(long id,ItsmDto.CategoriaEntrada entrada){var c=obter(id);c.nome=entrada.nome().strip();c.descricao=entrada.descricao().strip();c.ativa=entrada.ativa();return dto(c);}
    @Transactional(readOnly=true) public List<ItsmDto.RegraSla> regras(long categoriaId){obter(categoriaId);return regras.findByCategoriaIdOrderByPrioridade(categoriaId).stream().map(this::regraDto).toList();}
    @PreAuthorize("hasRole('ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.RegraSla configurar(long categoriaId,ItsmDto.SlaEntrada entrada){
        obter(categoriaId);if(entrada.primeiraRespostaMinutos()<1||entrada.resolucaoMinutos()<entrada.primeiraRespostaMinutos())throw new RegraNegocioException("Resolução deve ter prazo igual ou superior à primeira resposta.");
        var r=regras.findByCategoriaIdAndPrioridade(categoriaId,entrada.prioridade().name()).orElseGet(RegraSlaEntity::new);
        r.categoriaId=categoriaId;r.prioridade=entrada.prioridade().name();r.primeiraRespostaMinutos=entrada.primeiraRespostaMinutos();r.resolucaoMinutos=entrada.resolucaoMinutos();return regraDto(regras.saveAndFlush(r));
    }
    private CategoriaEntity obter(long id){return categorias.findById(id).orElseThrow(()->new RecursoNaoEncontradoException("Categoria não encontrada."));}
    private ItsmDto.Categoria dto(CategoriaEntity c){return new ItsmDto.Categoria(c.id,c.nome,c.descricao,c.ativa);}
    private ItsmDto.RegraSla regraDto(RegraSlaEntity r){return new ItsmDto.RegraSla(r.id,r.categoriaId,Prioridade.valueOf(r.prioridade),r.primeiraRespostaMinutos,r.resolucaoMinutos);}
}
