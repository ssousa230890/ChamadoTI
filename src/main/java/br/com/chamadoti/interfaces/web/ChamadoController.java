package br.com.chamadoti.interfaces.web;
import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.ChamadoService;
import br.com.chamadoti.domain.chamado.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/chamados") @Validated
@io.swagger.v3.oas.annotations.tags.Tag(name="Chamados")
public class ChamadoController {
    private final ChamadoService service;
    public ChamadoController(ChamadoService service){this.service=service;}
    @GetMapping public Page<ItsmDto.Chamado> listar(@RequestParam(required=false) @Size(max=40) String protocolo,
            @RequestParam(required=false) @Size(max=160) String texto,@RequestParam(required=false) StatusChamado status,
            @RequestParam(required=false) Prioridade prioridade,@RequestParam(required=false) Long categoriaId,
            @RequestParam(required=false) Long tecnicoId,@org.springdoc.core.annotations.ParameterObject Pageable pageable){
        return service.pesquisar(new ItsmDto.Filtro(protocolo,texto,status,prioridade,categoriaId,tecnicoId),pageable);
    }
    @GetMapping("/{id}") public ItsmDto.Chamado buscar(@PathVariable long id){return service.buscar(id);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public ItsmDto.Chamado abrir(@Valid @RequestBody ItsmDto.Abertura entrada){return service.abrir(entrada);}
    @PostMapping("/{id}/tecnico") public ItsmDto.Chamado atribuir(@PathVariable long id,@RequestBody ItsmDto.Atribuicao entrada){
        service.atribuir(id,entrada.tecnicoId()==null?null:new Tecnico("Selecionado","Suporte",entrada.tecnicoId()));return service.buscar(id);
    }
    @PostMapping("/{id}/resolver") public ItsmDto.Chamado resolver(@PathVariable long id,@Valid @RequestBody ItsmDto.Resolucao entrada){return service.resolverComArtigo(id,entrada.resolucao(),entrada.artigoId());}
    @PostMapping("/{id}/cancelar") public ItsmDto.Chamado cancelar(@PathVariable long id){service.cancelar(id);return service.buscar(id);}
    @PostMapping("/{id}/status") public ItsmDto.Chamado status(@PathVariable long id,@Valid @RequestBody ItsmDto.Transicao entrada){return service.transicionar(id,entrada);}
    @PutMapping("/{id}/prioridade") public ItsmDto.Chamado prioridade(@PathVariable long id,@Valid @RequestBody ItsmDto.Reclassificacao entrada){return service.reclassificar(id,entrada);}
    @GetMapping("/{id}/historico") public Page<ItsmDto.Historico> historico(@PathVariable long id,@org.springdoc.core.annotations.ParameterObject Pageable pageable){return service.historico(id,pageable);}
    @PostMapping("/{id}/comentarios") @ResponseStatus(HttpStatus.CREATED) public ItsmDto.Historico comentar(@PathVariable long id,@Valid @RequestBody ItsmDto.Comentario entrada){return service.comentar(id,entrada);}
}