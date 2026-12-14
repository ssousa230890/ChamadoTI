package br.com.chamadoti;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Scanner;
import br.com.chamadoti.application.service.ChamadoService;
import br.com.chamadoti.interfaces.console.MenuConsole;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import br.com.chamadoti.config.AplicacaoWeb;
import br.com.chamadoti.application.service.AuthService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.AuthenticationException;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        if (Arrays.stream(args).noneMatch("--console"::equals)) {
            SpringApplication.run(AplicacaoWeb.class, args);
            return;
        }
        SpringApplication application = new SpringApplication(AplicacaoWeb.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        String[] parametros = Arrays.stream(args).filter(a -> !a.equals("--console")).toArray(String[]::new);
        try (var contexto = application.run(parametros);
             Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            var auth = contexto.getBean(AuthService.class);
            for (int tentativa = 0; tentativa < 3; tentativa++) {
                System.out.print("E-mail: ");
                if (!scanner.hasNextLine()) return;
                String email = scanner.nextLine();
                String senha;
                if (System.console() != null) {
                    char[] caracteres = System.console().readPassword("Senha: ");
                    if (caracteres == null) return;
                    senha = new String(caracteres); Arrays.fill(caracteres, '\0');
                } else {
                    System.out.print("Senha: ");
                    if (!scanner.hasNextLine()) return;
                    senha = scanner.nextLine();
                }
                try {
                    SecurityContextHolder.getContext().setAuthentication(auth.autenticarConsole(email, senha));
                    new MenuConsole(contexto.getBean(ChamadoService.class),
                            contexto.getBean(br.com.chamadoti.application.service.CatalogoService.class),
                            contexto.getBean(br.com.chamadoti.application.service.ConhecimentoService.class),
                            contexto.getBean(br.com.chamadoti.application.service.DashboardService.class), scanner).executar();
                    return;
                } catch (AuthenticationException e) { System.out.println("E-mail ou senha inválidos."); }
                finally { SecurityContextHolder.clearContext(); }
            }
            System.out.println("Limite de tentativas atingido.");
        }
    }
}
