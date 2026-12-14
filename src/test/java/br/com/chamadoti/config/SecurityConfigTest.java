package br.com.chamadoti.config;

import br.com.chamadoti.infrastructure.persistence.entity.UsuarioEntity;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;
import jakarta.validation.Validation;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityConfigTest {
    @Test void producaoExigeChaveExternaENaoCriaArquivoLocal() throws Exception {
        var env=new MockEnvironment();env.setActiveProfiles("prod");
        var arquivo=Files.createTempDirectory("jwt-prod-").resolve("jwt.key");
        assertThrows(IllegalStateException.class,()->new JwtConfig().jwtKey(env,"",arquivo.toString()));
        assertFalse(Files.exists(arquivo));
        assertThrows(IllegalStateException.class,()->new JwtConfig().jwtKey(env,"Y3VydGE=",arquivo.toString()));
    }

    @Test void bootstrapCriaAdminUmaVezComHashESemRedefinirContaExistente() throws Exception {
        var repo=mock(UsuarioJpaRepository.class);var encoder=mock(PasswordEncoder.class);
        when(encoder.encode("SenhaBootstrap@2026")).thenReturn("hash-bcrypt");
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var runner=new BootstrapAdminConfig().bootstrapAdmin(repo,encoder,factory.getValidator(),"admin@example.com","SenhaBootstrap@2026");
            runner.run(null);
            var captor=ArgumentCaptor.forClass(UsuarioEntity.class);verify(repo).saveAndFlush(captor.capture());
            assertEquals("ADMIN",captor.getValue().perfil);assertTrue(captor.getValue().ativo);assertEquals("hash-bcrypt",captor.getValue().senhaHash);
            when(repo.existsByPerfilAndAtivoTrue("ADMIN")).thenReturn(true);
            runner.run(null);verify(repo,times(1)).saveAndFlush(any());
        }
    }

    @Test void bootstrapSemCredenciaisNaoPermitePrimeiraInicializacaoProd() throws Exception {
        var repo=mock(UsuarioJpaRepository.class);
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var runner=new BootstrapAdminConfig().bootstrapAdmin(repo,mock(PasswordEncoder.class),factory.getValidator(),"","");
            assertThrows(IllegalStateException.class,()->runner.run(null));verify(repo,never()).saveAndFlush(any());
        }
    }
}
