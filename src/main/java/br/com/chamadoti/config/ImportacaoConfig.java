package br.com.chamadoti.config;

import br.com.chamadoti.infrastructure.migration.ImportadorLegado;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ImportacaoConfig {
    @Bean
    @ConditionalOnProperty(name = "chamadoti.importacao.habilitada", havingValue = "true")
    ApplicationRunner importarLegado(ImportadorLegado importador,
            @Value("${chamadoti.importacao.arquivo}") String arquivo) {
        return args -> {
            int total = importador.importar(Path.of(arquivo));
            LoggerFactory.getLogger(ImportacaoConfig.class).info("Importação legada concluída: {} chamados novos.", total);
        };
    }
}
