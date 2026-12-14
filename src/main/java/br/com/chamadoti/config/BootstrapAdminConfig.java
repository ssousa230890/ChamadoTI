package br.com.chamadoti.config;

import br.com.chamadoti.application.dto.UsuarioDto;
import br.com.chamadoti.application.service.AuthService;
import br.com.chamadoti.domain.usuario.Perfil;
import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("prod")
public class BootstrapAdminConfig {
    @Bean ApplicationRunner bootstrapAdmin(UsuarioJpaRepository usuarios, PasswordEncoder encoder, Validator validator,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String senha) {
        return args -> {
            if (usuarios.existsByPerfilAndAtivoTrue("ADMIN")) return;
            var entrada = new UsuarioDto.Criacao("Administrador", email.strip(), senha, Perfil.ADMIN, null);
            if (!validator.validate(entrada).isEmpty()) {
                throw new IllegalStateException("Sem administrador ativo. Configure BOOTSTRAP_ADMIN_EMAIL e BOOTSTRAP_ADMIN_PASSWORD para a primeira inicialização.");
            }
            AuthService.validarSenha(senha);
            String normalizado=email.strip().toLowerCase(Locale.ROOT);
            if (usuarios.findByEmail(normalizado).isPresent()) throw new IllegalStateException("O e-mail de bootstrap já pertence a outra conta. Use um e-mail novo.");
            var u=new UsuarioEntity();u.nome="Administrador";u.email=normalizado;u.perfil="ADMIN";
            u.senhaHash=encoder.encode(senha);u.ativo=true;u.criadoEm=LocalDateTime.now();usuarios.saveAndFlush(u);
        };
    }
}
