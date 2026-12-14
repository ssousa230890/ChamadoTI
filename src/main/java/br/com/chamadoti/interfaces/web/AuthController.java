package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.*;
import br.com.chamadoti.application.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@io.swagger.v3.oas.annotations.tags.Tag(name="Autenticação")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service=service; }
    @PostMapping("/login") public ResponseEntity<AuthDto.Token> login(@Valid @RequestBody AuthDto.Login entrada) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.login(entrada));
    }
    @GetMapping("/me") public ResponseEntity<UsuarioDto> atual() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.atual());
    }
    @PutMapping("/senha") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void senha(@Valid @RequestBody AuthDto.TrocaSenha entrada) { service.trocarSenha(entrada); }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT) public void logout() { service.logout(); }
}
