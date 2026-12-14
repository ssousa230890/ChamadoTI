package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.ExperienciaDto;
import br.com.chamadoti.application.service.ExperienciaService;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated @RequestMapping("/api")
@io.swagger.v3.oas.annotations.tags.Tag(name="Busca e sugestões")
public class ExperienciaController {
    private final ExperienciaService service;
    public ExperienciaController(ExperienciaService service){this.service=service;}
    @GetMapping("/busca") public List<ExperienciaDto.Resultado> buscar(@RequestParam @Size(min=2,max=160) String texto){return service.buscar(texto);}
    @GetMapping("/artigos/sugestoes") public List<ExperienciaDto.Sugestao> sugerir(@RequestParam(required=false) Long categoriaId,
            @RequestParam(required=false) @Size(max=1000) String texto){return service.sugerir(categoriaId,texto);}
}
