package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.application.dto.UsuarioDto;
import br.com.chamadoti.application.service.UsuarioService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
@io.swagger.v3.oas.annotations.tags.Tag(name="Usuários")
public class UsuarioController {
    private final UsuarioService service;
    public UsuarioController(UsuarioService service) { this.service=service; }
    @GetMapping public Page<UsuarioDto> listar(@org.springdoc.core.annotations.ParameterObject Pageable pageable) { return service.listar(pageable); }
    @GetMapping("/{id}") public UsuarioDto buscar(@PathVariable long id) { return service.buscar(id); }
    @GetMapping("/tecnicos") public List<UsuarioDto> tecnicos() { return service.tecnicos(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public UsuarioDto criar(@Valid @RequestBody UsuarioDto.Criacao entrada) { return service.criar(entrada); }
    @PutMapping("/{id}") public UsuarioDto atualizar(@PathVariable long id,@Valid @RequestBody UsuarioDto.Atualizacao entrada) { return service.atualizar(id,entrada); }
    @PutMapping("/{id}/senha") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void senha(@PathVariable long id,@Valid @RequestBody UsuarioDto.NovaSenha entrada) { service.redefinirSenha(id,entrada); }
}
