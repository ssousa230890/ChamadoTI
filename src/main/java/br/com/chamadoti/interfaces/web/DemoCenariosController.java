package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.service.DemoCenariosService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @Profile("demo & !prod")
@RequestMapping("/api/admin/demo")
public class DemoCenariosController {
    private final DemoCenariosService service;
    public DemoCenariosController(DemoCenariosService service){this.service=service;}
    @PostMapping("/renovar-cenarios")
    public ResponseEntity<DemoCenariosService.Resultado> renovar() {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(service.renovar());
    }
}
