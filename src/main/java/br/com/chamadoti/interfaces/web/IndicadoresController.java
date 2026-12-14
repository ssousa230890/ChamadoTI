package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.IndicadoresDto;
import br.com.chamadoti.application.service.IndicadoresService;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/indicadores")
@io.swagger.v3.oas.annotations.tags.Tag(name="Indicadores gerenciais")
public class IndicadoresController {
    private final IndicadoresService service;
    public IndicadoresController(IndicadoresService service){this.service=service;}
    @GetMapping public IndicadoresDto.Painel calcular(@RequestParam(defaultValue="30D") String periodo,
            @RequestParam(required=false) Long categoriaId,@RequestParam(required=false) Long tecnicoId,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim){
        return service.calcular(periodo,categoriaId,tecnicoId,inicio,fim);
    }
}
