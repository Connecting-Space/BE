package CS.back.qa.fixture;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class QaE2eFixtureSeedRunnerProfileTest {
    @Test void mutationProfileDoesNotRegisterTheDesktopQaSeederRunner() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("qa-mutation");
            context.register(QaE2eFixtureSeedRunner.class);
            context.refresh();
            assertFalse(context.containsBean("qaE2eFixtureSeedRunner"));
        }
    }
}
