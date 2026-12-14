package br.com.chamadoti.config;

import br.com.chamadoti.application.service.DemoCenariosService;
import br.com.chamadoti.interfaces.web.DemoCenariosController;
import br.com.chamadoti.infrastructure.persistence.repository.ChamadoJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class DemoProfileTest {
    private final ApplicationContextRunner runner=new ApplicationContextRunner()
        .withUserConfiguration(DemoCenariosService.class,DemoCenariosController.class)
        .withBean(EntityManager.class,()->mock(EntityManager.class))
        .withBean(ChamadoJpaRepository.class,()->mock(ChamadoJpaRepository.class))
        .withBean(Clock.class,Clock::systemUTC);
    @Test void ausenteSemDemoEEmQualquerCombinacaoComProducao(){
        for(String perfis:new String[]{"test","prod","prod,demo","prod,demo,showcase"})
            runner.withPropertyValues("spring.profiles.active="+perfis).run(c->{
                assertTrue(c.getBeansOfType(DemoCenariosService.class).isEmpty());
                assertTrue(c.getBeansOfType(DemoCenariosController.class).isEmpty());
            });
    }
    @Test void disponivelSomenteComDemoSemProducao(){
        runner.withPropertyValues("spring.profiles.active=demo").run(c->{
            assertEquals(1,c.getBeansOfType(DemoCenariosService.class).size());
            assertEquals(1,c.getBeansOfType(DemoCenariosController.class).size());
        });
    }
}
