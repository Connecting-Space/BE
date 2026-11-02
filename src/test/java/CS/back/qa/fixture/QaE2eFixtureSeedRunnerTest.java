package CS.back.qa.fixture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

class QaE2eFixtureSeedRunnerTest {
    private final QaE2eFixtureSeedRunner configuration = new QaE2eFixtureSeedRunner();
    private final ApplicationArguments arguments = new DefaultApplicationArguments();

    @Test
    void successful_seed_closes_the_web_context_for_a_one_shot_exit() throws Exception {
        QaE2eFixtureSeeder seeder = mock(QaE2eFixtureSeeder.class);
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);

        ApplicationRunner runner = configuration.qaE2eFixtureSeedApplicationRunner(seeder, context);
        runner.run(arguments);

        verify(seeder).seedOnce();
        verify(context).close();
    }

    @Test
    void failed_seed_keeps_the_context_open_so_boot_reports_a_failure() {
        QaE2eFixtureSeeder seeder = mock(QaE2eFixtureSeeder.class);
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        doThrow(new IllegalStateException("fixture failed before completion")).when(seeder).seedOnce();

        ApplicationRunner runner = configuration.qaE2eFixtureSeedApplicationRunner(seeder, context);

        assertThrows(IllegalStateException.class, () -> runner.run(arguments));
        verify(context, never()).close();
    }

    @Test
    void qa_seed_runner_initializes_in_an_application_context_and_closes_after_success() throws Exception {
        QaE2eFixtureSeeder seeder = mock(QaE2eFixtureSeeder.class);
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().setActiveProfiles("qa-e2e");
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("qa-seed-test", Map.of("qa-e2e.fixture-seed.enabled", "true")));
        context.registerBean(QaE2eFixtureSeeder.class, () -> seeder);
        context.register(QaE2eFixtureSeedRunner.class);
        context.refresh();

        context.getBean(ApplicationRunner.class).run(arguments);

        verify(seeder).seedOnce();
        org.junit.jupiter.api.Assertions.assertFalse(context.isActive());
    }
}
