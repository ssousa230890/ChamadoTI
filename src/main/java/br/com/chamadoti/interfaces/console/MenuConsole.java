package br.com.chamadoti.interfaces.console;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.*;
import br.com.chamadoti.domain.chamado.*;
import br.com.chamadoti.domain.exception.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

public final class MenuConsole {
    private final ChamadoService chamados;private final CatalogoService catalogo;
    private final ConhecimentoService artigos;private final DashboardService dashboard;private final Scanner scanner;
    public MenuConsole(ChamadoService chamados,CatalogoService catalogo,ConhecimentoService artigos,DashboardService dashboard,Scanner scanner){
        this.chamados=chamados;this.catalogo=catalogo;this.artigos=artigos;this.dashboard=dashboard;this.scanner=scanner;
    }
    public void executar(){
        boolean continuar=true;
        while(continuar){
            System.out.print("""

                === ChamadoTI ===
                1 - Abrir chamado classificado
                2 - Listar chamados (paginado)
                3 - Consultar chamado
                4 - Assumir / atribuir técnico (após triagem)
                5 - Resolver chamado
                6 - Cancelar chamado
                7 - Filtrar por status
                8 - Alterar status / confirmar fechamento
                9 - Comentário público / nota interna
                10 - Histórico
                11 - Pesquisar artigos
                12 - Criar artigo
                13 - Reclassificar prioridade
                14 - Dashboard (ADMIN)
                15 - Categorias e regras de SLA
                16 - Configurar SLA (ADMIN)
                17 - Buscar chamados por texto / protocolo
                0 - Sair
                Opção: """);
            try{
                switch(ler("")){
                    case "1"->abrir();
                    case "2"->listar(ItsmDto.Filtro.vazio());
                    case "3"->exibir(chamados.buscar(id()));
                    case "4"->{long id=id();String responsavel=ler("ID do responsável (vazio para assumir): ");chamados.atribuir(id,responsavel.isBlank()?null:new Tecnico("Selecionado","Suporte",Long.valueOf(responsavel)));System.out.println("Responsável atribuído.");}
                    case "5"->{long id=id();String solucao=ler("Solução: ");String artigo=ler("ID do artigo (opcional): ");exibir(chamados.resolverComArtigo(id,solucao,artigo.isBlank()?null:Long.valueOf(artigo)));}
                    case "6"->{chamados.cancelar(id());System.out.println("Chamado cancelado.");}
                    case "7"->{var status=escolher(StatusChamado.values());listar(new ItsmDto.Filtro(null,null,status,null,null,null));}
                    case "8"->{long id=id();var status=escolher(StatusChamado.values());String solucao=status==StatusChamado.RESOLVIDO?ler("Solução: "):null;exibir(chamados.transicionar(id,new ItsmDto.Transicao(status,solucao,null)));}
                    case "9"->{long id=id();boolean interno=ler("Nota interna? (s/n): ").equalsIgnoreCase("s");chamados.comentar(id,new ItsmDto.Comentario(ler("Texto: "),interno));System.out.println("Interação registrada.");}
                    case "10"->historico(id());
                    case "11"->pesquisarArtigos();
                    case "12"->{long categoria=categoria();String titulo=ler("Título: ");String texto=ler("Conteúdo: ");System.out.println(artigos.criar(new ItsmDto.ArtigoEntrada(categoria,titulo,texto,ler("Publicar? (s/n): ").equalsIgnoreCase("s"))));}
                    case "13"->{long id=id();var p=escolher(Prioridade.values());exibir(chamados.reclassificar(id,new ItsmDto.Reclassificacao(p,ler("Justificativa: "))));}
                    case "14"->System.out.println(dashboard.calcular(null,null));
                    case "15"->{long categoria=categoria();catalogo.regras(categoria).forEach(System.out::println);}
                    case "16"->{long categoria=categoria();var p=escolher(Prioridade.values());int resposta=Integer.parseInt(ler("Primeira resposta (minutos): "));int resolucao=Integer.parseInt(ler("Resolução (minutos): "));System.out.println(catalogo.configurar(categoria,new ItsmDto.SlaEntrada(p,resposta,resolucao)));}
                    case "17"->{String texto=ler("Texto (opcional): ");String protocolo=ler("Protocolo (opcional): ");listar(new ItsmDto.Filtro(protocolo,texto,null,null,null,null));}
                    case "0"->continuar=false;
                    default->System.out.println("Opção inválida.");
                }
            }catch(RegraNegocioException|RecursoNaoEncontradoException|IllegalArgumentException e){System.out.println(e.getMessage());}
            catch(AccessDeniedException e){System.out.println("Seu perfil não permite esta operação.");}
            catch(AuthenticationException e){throw e;}
            catch(NoSuchElementException e){continuar=false;}
            catch(RuntimeException e){System.out.println("Não foi possível concluir. Confira os dados ou tente novamente.");}
        }
        System.out.println("Até logo!");
    }
    private void abrir(){String titulo=ler("Título: "),descricao=ler("Descrição: ");var tipo=escolher(TipoChamado.values());long categoria=categoria();var impacto=escolher(Impacto.values());var urgencia=escolher(Urgencia.values());exibir(chamados.abrir(new ItsmDto.Abertura(titulo,descricao,tipo,categoria,impacto,urgencia,null,null,null)));}
    private long categoria(){catalogo.listar().forEach(c->System.out.println(c.id()+" - "+c.nome()+(c.ativa()?"":" (inativa)")));return Long.parseLong(ler("ID da categoria: "));}
    private void listar(ItsmDto.Filtro filtro){int pagina=0;do{var p=chamados.pesquisar(filtro,PageRequest.of(pagina++,20));p.forEach(this::exibir);System.out.println("Página "+pagina+" de "+Math.max(1,p.getTotalPages())+" · "+p.getTotalElements()+" chamados");if(p.isLast())break;}while(ler("Próxima página? (s/n): ").equalsIgnoreCase("s"));}
    private void historico(long id){int pagina=0;do{var p=chamados.historico(id,PageRequest.of(pagina++,20));p.forEach(h->System.out.println("%s | %s | %s | %s | %s → %s".formatted(h.criadoEm(),h.autor(),h.visibilidade(),h.conteudo(),h.valorAnterior(),h.valorNovo())));if(p.isLast())break;}while(ler("Próxima página? (s/n): ").equalsIgnoreCase("s"));}
    private void pesquisarArtigos(){String texto=ler("Palavra-chave: ");int pagina=0;do{var p=artigos.pesquisar(texto,null,PageRequest.of(pagina++,20));p.forEach(System.out::println);if(p.isLast())break;}while(ler("Próxima página? (s/n): ").equalsIgnoreCase("s"));}
    private void exibir(ItsmDto.Chamado c){System.out.println("""

        #%d · %s | %s
        %s
        Solicitante: %s | Categoria: %s | Tipo: %s
        Prioridade: %s | Status: %s
        Técnico: %s
        SLA resposta: %s (até %s)
        SLA resolução: %s (até %s)
        Solução: %s
        """.formatted(c.id(),c.protocolo(),c.titulo(),c.descricao(),c.solicitante().nome(),c.categoria().nome(),c.tipo(),c.prioridade(),c.status(),c.tecnico()==null?"Não atribuído":c.tecnico().nome(),c.slaPrimeiraResposta().situacao(),c.slaPrimeiraResposta().prazo(),c.slaResolucao().situacao(),c.slaResolucao().prazo(),c.resolucao()==null?"Pendente":c.resolucao()));}
    private String ler(String mensagem){System.out.print(mensagem);return scanner.nextLine().strip();}
    private long id(){long id=Long.parseLong(ler("ID do chamado: "));if(id<=0)throw new IllegalArgumentException("ID deve ser positivo.");return id;}
    private <E extends Enum<E>> E escolher(E[] valores){for(int i=0;i<valores.length;i++)System.out.println((i+1)+" - "+valores[i]);int i=Integer.parseInt(ler("Escolha: "))-1;if(i<0||i>=valores.length)throw new IllegalArgumentException("Escolha inválida.");return valores[i];}
}