package br.com.chamadoti.interfaces.web;
import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.ConhecimentoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/artigos") @Validated
@io.swagger.v3.oas.annotations.tags.Tag(name="Base de conhecimento")
public class ConhecimentoController {
    private final ConhecimentoService service;
    public ConhecimentoController(ConhecimentoService service){this.service=service;}
    @GetMapping public Page<ItsmDto.Artigo> pesquisar(@RequestParam(required=false) @Size(max=160) String texto,@RequestParam(required=false) Long categoriaId,@org.springdoc.core.annotations.ParameterObject Pageable pageable){return service.pesquisar(texto,categoriaId,pageable);}
    @GetMapping("/{id}") public ItsmDto.Artigo buscar(@PathVariable long id){return service.buscar(id);}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public ItsmDto.Artigo criar(@Valid @RequestBody ItsmDto.ArtigoEntrada e){return service.criar(e);}
    @PutMapping("/{id}") public ItsmDto.Artigo atualizar(@PathVariable long id,@Valid @RequestBody ItsmDto.ArtigoEntrada e){return service.atualizar(id,e);}
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void remover(@PathVariable long id){service.remover(id);}
}
