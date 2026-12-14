package br.com.chamadoti.config;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import br.com.chamadoti.domain.repository.ChamadoRepository;
import br.com.chamadoti.application.service.ChamadoService;
import br.com.chamadoti.infrastructure.security.IdentidadeAtual;
import br.com.chamadoti.infrastructure.persistence.repository.UsuarioJpaRepository;

@SpringBootApplication(scanBasePackages = "br.com.chamadoti")
@EntityScan("br.com.chamadoti.infrastructure.persistence.entity")
@EnableJpaRepositories("br.com.chamadoti.infrastructure.persistence.repository")
public class AplicacaoWeb {
}
