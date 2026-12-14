package br.com.chamadoti.interfaces.web;
import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.DashboardService;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
@Deprecated(since="1.0.0", forRemoval=false)
@RestController @RequestMapping("/api/dashboard")
@io.swagger.v3.oas.annotations.tags.Tag(name="Indicadores gerenciais")
public class DashboardController {
    private final DashboardService service;
    public DashboardController(DashboardService service){this.service=service;}
    @io.swagger.v3.oas.annotations.Operation(deprecated=true, description="Compatibilidade. Prefira GET /api/indicadores; mesmas regras de calculo.")
    @GetMapping public ItsmDto.Dashboard calcular(@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim){return service.calcular(inicio,fim);}
    @io.swagger.v3.oas.annotations.Operation(deprecated=true, description="Compatibilidade. Prefira GET /api/indicadores; series limitadas a 30 dias ou 12 meses.")
    @GetMapping("/executivo") public br.com.chamadoti.application.dto.ExperienciaDto.Painel painel(
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim,
            @RequestParam(required=false) Long categoriaId,@RequestParam(required=false) Long tecnicoId,
            @RequestParam(defaultValue="false") boolean todos){return service.painel(inicio,fim,categoriaId,tecnicoId,todos);}
}
