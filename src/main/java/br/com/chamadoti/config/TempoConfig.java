package br.com.chamadoti.config;
import java.time.*;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
@Configuration
public class TempoConfig {
    @Bean Clock clock(@Value("${chamadoti.time-zone:America/Sao_Paulo}") String zona) { return Clock.system(ZoneId.of(zona)); }
}
