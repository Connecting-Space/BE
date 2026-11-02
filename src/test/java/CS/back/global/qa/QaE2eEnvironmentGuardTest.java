package CS.back.global.qa;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class QaE2eEnvironmentGuardTest {
    private MockEnvironment approvedEnvironment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("qa-e2e");
        return environment
                .withProperty("spring.datasource.url", "jdbc:mysql://mysql:3306/booster_qa_e2e")
                .withProperty("spring.data.mongodb.uri", "mongodb://qa@mongo:27017/booster_qa_e2e")
                .withProperty("spring.data.mongodb.database", "booster_qa_e2e")
                .withProperty("qa-e2e.s3.endpoint", "http://s3mock:9090")
                .withProperty("aws.s3-bucket", "booster-qa-e2e")
                .withProperty("qa-e2e.s3.namespace-prefix", "qa-e2e")
                .withProperty("spring.mail.host", "mailpit")
                .withProperty("spring.mail.port", "1025")
                .withProperty("qa-e2e.fixture-seed.compose-project", "booster-qa-e2e")
                .withProperty("app.oauth2.enabled", "false")
                .withProperty("spring.task.scheduling.enabled", "false");
    }

    @Test
    void environmentAwareInitializationAllowsApprovedQaEnvironment() {
        QaE2eEnvironmentGuard guard = new QaE2eEnvironmentGuard();
        guard.setEnvironment(approvedEnvironment());
        assertDoesNotThrow(() -> guard.postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test
    void missingEnvironmentFailsClosed() {
        QaE2eEnvironmentGuard guard = new QaE2eEnvironmentGuard();
        assertThrows(IllegalStateException.class, () -> guard.postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test
    void unexpectedExternalStorageFailsClosed() {
        QaE2eEnvironmentGuard guard = new QaE2eEnvironmentGuard();
        guard.setEnvironment(approvedEnvironment().withProperty("qa-e2e.s3.endpoint", "https://s3.amazonaws.com"));
        assertThrows(IllegalStateException.class, () -> guard.postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test
    void springContextInvokesEnvironmentAwareBeforePostProcessing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(approvedEnvironment());
            context.register(QaE2eEnvironmentGuard.class);
            assertDoesNotThrow(context::refresh);
        }
    }
}
