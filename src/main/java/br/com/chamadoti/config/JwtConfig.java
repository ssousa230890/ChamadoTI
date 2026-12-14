package br.com.chamadoti.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

@Configuration
@EnableMethodSecurity
public class JwtConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean SecretKey jwtKey(Environment env,
            @Value("${chamadoti.jwt.secret-base64:}") String secret,
            @Value("${chamadoti.jwt.arquivo:dados/jwt.key}") String caminho) throws IOException {
        if (secret.isBlank()) {
            if (env.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("Configure JWT_SECRET_BASE64 em produção (ao menos 32 bytes aleatórios em Base64).");
            }
            Path arquivo = Path.of(caminho).toAbsolutePath();
            Files.createDirectories(arquivo.getParent());
            if (!Files.exists(arquivo)) {
                byte[] aleatorio = new byte[32]; new SecureRandom().nextBytes(aleatorio);
                try { Files.writeString(arquivo, Base64.getEncoder().encodeToString(aleatorio), StandardCharsets.US_ASCII, StandardOpenOption.CREATE_NEW); }
                catch (FileAlreadyExistsException ignored) { /* outra instância criou a chave */ }
            }
            secret = Files.readString(arquivo, StandardCharsets.US_ASCII).strip();
        }
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(secret); }
        catch (IllegalArgumentException e) { throw new IllegalStateException("Chave JWT deve estar em Base64 válido."); }
        if (bytes.length < 32) throw new IllegalStateException("Chave JWT exige no mínimo 32 bytes.");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean JwtEncoder jwtEncoder(SecretKey key) { return new NimbusJwtEncoder(new ImmutableSecret<>(key)); }

    @Bean JwtDecoder jwtDecoder(SecretKey key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> audience = jwt -> jwt.getAudience() != null && jwt.getAudience().contains("chamadoti") && jwt.getExpiresAt() != null
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Token inválido.", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer("chamadoti"), audience));
        return decoder;
    }
}
