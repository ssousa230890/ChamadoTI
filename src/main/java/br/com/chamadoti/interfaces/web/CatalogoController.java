package br.com.chamadoti.interfaces.web;
import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.CatalogoService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/categorias")
@io.swagger.v3.oas.annotations.tags.Tag(name="Categorias e SLA")
public class CatalogoController {
    private final CatalogoService service;
    public CatalogoController(CatalogoService service){this.service=service;}
    @GetMapping public List<ItsmDto.Categoria> listar(){return service.listar();}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public ItsmDto.Categoria criar(@Valid @RequestBody ItsmDto.CategoriaEntrada e){return service.criar(e);}
    @PutMapping("/{id}") public ItsmDto.Categoria atualizar(@PathVariable long id,@Valid @RequestBody ItsmDto.CategoriaEntrada e){return service.atualizar(id,e);}
    @GetMapping("/{id}/sla") public List<ItsmDto.RegraSla> regras(@PathVariable long id){return service.regras(id);}
    @PutMapping("/{id}/sla") public ItsmDto.RegraSla regra(@PathVariable long id,@Valid @RequestBody ItsmDto.SlaEntrada e){return service.configurar(id,e);}
}
