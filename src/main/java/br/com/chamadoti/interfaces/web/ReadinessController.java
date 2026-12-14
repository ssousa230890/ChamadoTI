package br.com.chamadoti.interfaces.web;

import java.util.Map;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReadinessController {
    private final ApplicationAvailability disponibilidade;
    public ReadinessController(ApplicationAvailability disponibilidade){this.disponibilidade=disponibilidade;}
    @GetMapping("/health") public ResponseEntity<Map<String,String>> pronto(){
        boolean pronto=disponibilidade.getReadinessState()==ReadinessState.ACCEPTING_TRAFFIC;
        return ResponseEntity.status(pronto?200:503).cacheControl(org.springframework.http.CacheControl.noStore())
                .body(Map.of("status",pronto?"UP":"INITIALIZING"));
    }
}
