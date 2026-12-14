package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.ItsmDto;
import br.com.chamadoti.application.service.RelatorioService;
import br.com.chamadoti.domain.chamado.*;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated @RequestMapping("/api/chamados/exportar")
@io.swagger.v3.oas.annotations.tags.Tag(name="Relatórios")
public class RelatorioController {
    private final RelatorioService service;
    public RelatorioController(RelatorioService service){this.service=service;}
    @GetMapping(produces="text/csv") public ResponseEntity<byte[]> exportar(@RequestParam(required=false) @Size(max=40) String protocolo,
            @RequestParam(required=false) @Size(max=160) String texto,@RequestParam(required=false) StatusChamado status,
            @RequestParam(required=false) Prioridade prioridade,@RequestParam(required=false) Long categoriaId,@RequestParam(required=false) Long tecnicoId){
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=chamadoti-relatorio.csv")
                .cacheControl(CacheControl.noStore()).body(service.exportar(new ItsmDto.Filtro(protocolo,texto,status,prioridade,categoriaId,tecnicoId)));
    }
}
