package br.com.chamadoti.config;

import br.com.chamadoti.infrastructure.security.TokenConverter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.URI;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {
    @Bean SecurityFilterChain apiSecurity(HttpSecurity http, TokenConverter converter, ObjectMapper json) throws Exception {
        http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(c -> c.disable()) // Somente Authorization: Bearer; não há cookies de autenticação.
            .formLogin(f -> f.disable()).httpBasic(b -> b.disable()).logout(l -> l.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.GET, "/", "/health", "/index.html", "/style.css", "/app.js", "/itsm.js", "/ui/**", "/vendor/**", "/favicon.ico",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers("/error").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req,res,ex) -> problema(json,req,res,401,"Autenticação necessária ou token inválido."))
                .accessDeniedHandler((req,res,ex) -> problema(json,req,res,403,"Você não tem permissão para esta operação.")))
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter))
                .authenticationEntryPoint((req,res,ex) -> problema(json,req,res,401,"Autenticação necessária ou token inválido."))
                .accessDeniedHandler((req,res,ex) -> problema(json,req,res,403,"Você não tem permissão para esta operação.")))
            .headers(h -> h.addHeaderWriter((req,res) -> {
                    // Swagger UI gera estilos inline; a interface da aplicação mantém a política estrita.
                    String estilos = req.getRequestURI().startsWith("/swagger-ui/") ? "'self' 'unsafe-inline'" : "'self'";
                    res.setHeader("Content-Security-Policy", "default-src 'self'; script-src 'self' https://cdn.jsdelivr.net; style-src " + estilos
                            + "; connect-src 'self'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'self'; form-action 'self'");
                })
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    private static void problema(ObjectMapper json, HttpServletRequest req, HttpServletResponse res, int status, String detalhe) throws IOException {
        res.setStatus(status); res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE); res.setCharacterEncoding("UTF-8");
        res.setHeader("Cache-Control", "no-store");
        if (status == 401) res.setHeader("WWW-Authenticate", "Bearer");
        var p = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status), detalhe);
        p.setInstance(URI.create(req.getRequestURI()));
        json.writeValue(res.getOutputStream(), p);
    }
}
