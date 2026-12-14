package br.com.chamadoti.application.service;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.exception.*;
import br.com.chamadoti.domain.sla.CalculadoraSla;
import br.com.chamadoti.infrastructure.persistence.entity.*;
import br.com.chamadoti.infrastructure.persistence.repository.*;
import br.com.chamadoti.infrastructure.persistence.specification.ChamadoSpecifications;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import jakarta.persistence.EntityManager;
import java.time.*;
import java.util.*;
import org.hibernate.Hibernate;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("isAuthenticated() and @identidadeAtual.valida()")
public class ChamadoService {
    private final ChamadoJpaRepository chamados;
    private final CategoriaJpaRepository categorias;
    private final UsuarioJpaRepository usuarios;
    private final RegraSlaJpaRepository regras;
    private final HistoricoJpaRepository historicos;
    private final ArtigoJpaRepository artigos;
    private final IdentidadeAtual identidade;
    private final EntityManager em;
    private final Clock clock;
    public ChamadoService(ChamadoJpaRepository chamados,CategoriaJpaRepository categorias,UsuarioJpaRepository usuarios,
            RegraSlaJpaRepository regras,HistoricoJpaRepository historicos,ArtigoJpaRepository artigos,IdentidadeAtual identidade,EntityManager em,Clock clock) {
        this.chamados=chamados;this.categorias=categorias;this.usuarios=usuarios;this.regras=regras;
        this.historicos=historicos;this.artigos=artigos;this.identidade=identidade;this.em=em;this.clock=clock;
    }
    public ItsmDto.Chamado abrir(ItsmDto.Abertura entrada) {
        validarTexto(entrada.titulo(),160,"Título");validarTexto(entrada.descricao(),10000,"Descrição");
        var c=new ChamadoEntity();c.id=((Number)em.createNativeQuery("SELECT nextval('chamado_id_seq')").getSingleResult()).longValue();
        c.abertoEm=LocalDateTime.now(clock);c.protocolo=entrada.tipo().protocolo(c.abertoEm.getYear(),c.id);c.tipo=entrada.tipo().name();
        c.titulo=entrada.titulo().strip();c.descricao=entrada.descricao().strip();c.solicitante=identidade.usuario();c.status=StatusChamado.ABERTO;
        c.categoria=entrada.categoriaId()==null?categorias.findByNome("Geral").orElseThrow(()->new RegraNegocioException("Informe uma categoria ativa.")):categorias.findById(entrada.categoriaId()).orElseThrow(()->naoEncontrado("Categoria"));
        if(!c.categoria.ativa)throw new RegraNegocioException("Categoria inativa.");
        c.impacto=entrada.impacto().name();c.urgencia=entrada.urgencia().name();
        c.prioridade=CicloVidaChamado.prioridade(entrada.impacto(),entrada.urgencia());
        if(equipe()&&entrada.prioridade()!=null)c.prioridade=entrada.prioridade();
        prazos(c);chamados.saveAndFlush(c);auditar(c,"ABERTURA","Chamado aberto.",null,c.status.name());return dto(c);
    }
    // Compatibilidade dos casos de uso do console anterior; a identidade sempre vem da autenticação.
    public ItsmDto.Chamado abrir(String titulo,String descricao,Solicitante ignorado,Prioridade prioridade) {
        return abrir(new ItsmDto.Abertura(titulo,descricao,TipoChamado.INCIDENTE,null,Impacto.MEDIO,Urgencia.MEDIA,prioridade,null,null));
    }
    @Transactional(readOnly=true)
    public ItsmDto.Chamado buscar(long id) { var c=obter(id,false);permitirLeitura(c);return dto(c); }
    @Transactional(readOnly=true)
    public Page<ItsmDto.Chamado> pesquisar(ItsmDto.Filtro filtro,Pageable pagina) {
        var u=identidade.autenticacao();Long dono=u.getPerfil().equals("SOLICITANTE")?u.getId():null;
        return chamados.findAll(ChamadoSpecifications.filtrar(filtro,dono),pagina(pagina,false)).map(this::dto);
    }
    @Transactional(readOnly=true)
    public List<ItsmDto.Chamado> listar() { return List.copyOf(pesquisar(ItsmDto.Filtro.vazio(),PageRequest.of(0,100)).getContent()); }
    @Transactional(readOnly=true)
    public List<ItsmDto.Chamado> listarPorStatus(StatusChamado status) {
        return List.copyOf(pesquisar(new ItsmDto.Filtro(null,null,status,null,null,null),PageRequest.of(0,100)).getContent());
    }
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public void atribuir(long id,Tecnico tecnico) {
        var c=obter(id,true);var operador=identidade.autenticacao();
        if(c.status!=StatusChamado.EM_TRIAGEM)throw new RegraNegocioException("Atribua um técnico após colocar o chamado em triagem.");
        Long responsavelId=tecnico==null||tecnico.usuarioId()==null?operador.getId():tecnico.usuarioId();
        if(!operador.getPerfil().equals("ADMIN")&&!operador.getId().equals(responsavelId))throw new AccessDeniedException("Técnicos só podem assumir para si.");
        var responsavel=usuarios.findById(responsavelId).map(u->Hibernate.unproxy(u,UsuarioEntity.class))
                .filter(u->u.ativo&&!u.perfil.equals("SOLICITANTE")).orElseThrow(()->new RegraNegocioException("Selecione um técnico ativo."));
        String anterior=c.tecnico==null?null:c.tecnico.getNome();c.tecnico=responsavel;
        auditar(c,"ATRIBUICAO","Responsável atribuído.",anterior,responsavel.nome);mover(c,StatusChamado.EM_ATENDIMENTO,null,null);
    }
    public ItsmDto.Chamado transicionar(long id,ItsmDto.Transicao entrada) {
        var c=obter(id,true);permitirLeitura(c);
        if(entrada.status()==StatusChamado.FECHADO) {
            var u=identidade.autenticacao();if(!u.getPerfil().equals("ADMIN")&&!c.solicitante.getId().equals(u.getId()))throw new AccessDeniedException("Somente o solicitante ou administrador confirma o fechamento.");
        } else { exigirEquipe(); }
        if(entrada.status()==StatusChamado.EM_ATENDIMENTO&&c.status==StatusChamado.EM_TRIAGEM)
            throw new RegraNegocioException("Use a atribuição de técnico para iniciar o atendimento.");
        mover(c,entrada.status(),entrada.solucao(),entrada.artigoId());return dto(c);
    }
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public void resolver(long id,String solucao) { resolverComArtigo(id,solucao,null); }
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Chamado resolverComArtigo(long id,String solucao,Long artigoId) {
        var c=obter(id,true);mover(c,StatusChamado.RESOLVIDO,solucao,artigoId);return dto(c);
    }
    public void cancelar(long id) { var c=obter(id,true);permitirLeitura(c);mover(c,StatusChamado.CANCELADO,null,null); }
    @PreAuthorize("hasAnyRole('TECNICO','ADMIN') and @identidadeAtual.valida()")
    public ItsmDto.Chamado reclassificar(long id,ItsmDto.Reclassificacao entrada) {
        validarTexto(entrada.justificativa(),1000,"Justificativa");var c=obter(id,true);
        if(CicloVidaChamado.encerrado(c.status))throw new RegraNegocioException("Chamado encerrado não pode ser reclassificado.");
        String anterior=c.prioridade.name();c.prioridade=Objects.requireNonNull(entrada.prioridade());prazos(c);
        auditar(c,"PRIORIDADE",entrada.justificativa().strip()+" Prazos recalculados desde a abertura.",anterior,c.prioridade.name());chamados.flush();return dto(c);
    }
    public ItsmDto.Historico comentar(long id,ItsmDto.Comentario entrada) {
        validarTexto(entrada.conteudo(),10000,"Comentário");var c=obter(id,true);permitirLeitura(c);
        if(entrada.interno())exigirEquipe();
        if(c.status==StatusChamado.FECHADO||c.status==StatusChamado.CANCELADO)throw new RegraNegocioException("Chamado encerrado não recebe novas interações.");
        var h=new HistoricoEntity();h.chamadoId=c.id;h.autor=identidade.usuario();h.tipoEvento=entrada.interno()?"NOTA_INTERNA":"COMENTARIO";
        h.visibilidade=entrada.interno()?"INTERNO":"PUBLICO";h.conteudo=entrada.conteudo().strip();h.criadoEm=LocalDateTime.now(clock);
        if(!entrada.interno()&&equipe()&&c.primeiraRespostaEm==null)c.primeiraRespostaEm=h.criadoEm;
        if(!entrada.interno()&&c.status==StatusChamado.AGUARDANDO_USUARIO&&c.solicitante.getId().equals(h.autor.id))mover(c,StatusChamado.EM_ATENDIMENTO,null,null);
        return historicoDto(historicos.saveAndFlush(h));
    }
    @Transactional(readOnly=true)
    public Page<ItsmDto.Historico> historico(long id,Pageable pageable) {
        permitirLeitura(obter(id,false));boolean internas=equipe();
        return historicos.findAll((r,q,b)->internas?b.equal(r.get("chamadoId"),id):b.and(b.equal(r.get("chamadoId"),id),b.equal(r.get("visibilidade"),"PUBLICO")),pagina(pageable,true)).map(this::historicoDto);
    }
    private void mover(ChamadoEntity c,StatusChamado destino,String solucao,Long artigoId) {
        String resolucao=destino==StatusChamado.RESOLVIDO?solucao:c.solucao;
        CicloVidaChamado.validar(c.status,destino,c.tecnico!=null,resolucao);
        var agora=LocalDateTime.now(clock);String anterior=c.status.name();
        if(destino==StatusChamado.RESOLVIDO) {
            validarTexto(solucao,10000,"Solução");
            if(artigoId!=null){var a=artigos.findById(artigoId).filter(x->x.publicado).orElseThrow(()->naoEncontrado("Artigo publicado"));
                if(!a.categoriaId.equals(c.categoria.id))throw new RegraNegocioException("Artigo deve pertencer à categoria do chamado.");}
            c.solucao=solucao.strip();c.artigoSolucaoId=artigoId;c.resolvidoEm=agora;if(c.primeiraRespostaEm==null)c.primeiraRespostaEm=agora;
        }
        if(destino==StatusChamado.FECHADO)c.fechadoEm=agora;
        if(destino==StatusChamado.CANCELADO)c.canceladoEm=agora;
        c.status=destino;auditar(c,"STATUS","Status alterado.",anterior,destino.name());chamados.flush();
    }
    private void prazos(ChamadoEntity c) {
        var regra=regras.findByCategoriaIdAndPrioridade(c.categoria.id,c.prioridade.name()).orElseThrow(()->new RegraNegocioException("Categoria não tem regra de SLA para esta prioridade."));
        c.limitePrimeiraResposta=c.abertoEm.plusMinutes(regra.primeiraRespostaMinutos);c.limiteResolucao=c.abertoEm.plusMinutes(regra.resolucaoMinutos);
    }
    private void auditar(ChamadoEntity c,String tipo,String texto,String anterior,String novo) {
        var h=new HistoricoEntity();h.chamadoId=c.id;h.autor=identidade.usuario();h.tipoEvento=tipo;h.visibilidade="PUBLICO";
        h.conteudo=texto;h.valorAnterior=anterior;h.valorNovo=novo;h.criadoEm=LocalDateTime.now(clock);historicos.save(h);
    }
    private ChamadoEntity obter(long id,boolean bloquear) {
        var c=(bloquear?chamados.buscarParaAtualizar(id):chamados.findById(id)).orElseThrow(()->naoEncontrado("Chamado"));
        c.categoria=Hibernate.unproxy(c.categoria,CategoriaEntity.class);return c;
    }
    private void permitirLeitura(ChamadoEntity c) {
        var u=identidade.autenticacao();if(u.getPerfil().equals("SOLICITANTE")&&!c.solicitante.getId().equals(u.getId()))throw new AccessDeniedException("Você só pode consultar seus próprios chamados.");
    }
    private boolean equipe() { return !identidade.autenticacao().getPerfil().equals("SOLICITANTE"); }
    private void exigirEquipe() { if(!equipe())throw new AccessDeniedException("Operação reservada à equipe de suporte."); }
    private ItsmDto.Chamado dto(ChamadoEntity c) {
        var categoria=Hibernate.unproxy(c.categoria,CategoriaEntity.class);var agora=c.canceladoEm==null?LocalDateTime.now(clock):c.canceladoEm;
        return new ItsmDto.Chamado(c.id,c.protocolo,c.titulo,c.descricao,usuarioDto(c.solicitante),c.tecnico==null?null:usuarioDto(c.tecnico),
                new ItsmDto.Categoria(categoria.id,categoria.nome,categoria.descricao,categoria.ativa),TipoChamado.valueOf(c.tipo),Impacto.valueOf(c.impacto),Urgencia.valueOf(c.urgencia),
                c.prioridade,c.status,c.abertoEm,c.solucao,c.artigoSolucaoId,c.resolvidoEm,c.fechadoEm,
                CalculadoraSla.avaliar(c.abertoEm,c.limitePrimeiraResposta,c.primeiraRespostaEm,agora),
                CalculadoraSla.avaliar(c.abertoEm,c.limiteResolucao,c.resolvidoEm,agora),c.status!=StatusChamado.CANCELADO
                        && !((c.status==StatusChamado.RESOLVIDO||c.status==StatusChamado.FECHADO)&&c.resolvidoEm==null),c.versao);
    }
    private ItsmDto.Usuario usuarioDto(UsuarioEntity referencia) {var u=Hibernate.unproxy(referencia,UsuarioEntity.class);return new ItsmDto.Usuario(u.id,u.nome,u.email,u.especialidade);}
    private ItsmDto.Historico historicoDto(HistoricoEntity h) {return new ItsmDto.Historico(h.id,h.chamadoId,h.autor.getNome(),h.tipoEvento,h.visibilidade,h.conteudo,h.valorAnterior,h.valorNovo,h.criadoEm);}
    private static RecursoNaoEncontradoException naoEncontrado(String recurso) { return new RecursoNaoEncontradoException(recurso+" não encontrado."); }
    public static Pageable pagina(Pageable p,boolean ascendente) {return PageRequest.of(Math.max(0,p.getPageNumber()),Math.min(100,Math.max(1,p.getPageSize())),ascendente?Sort.by("id"):Sort.by("id").descending());}
    private static void validarTexto(String texto,int max,String campo) {if(texto==null||texto.isBlank()||texto.length()>max)throw new RegraNegocioException(campo+" obrigatório, com até "+max+" caracteres.");}
}
