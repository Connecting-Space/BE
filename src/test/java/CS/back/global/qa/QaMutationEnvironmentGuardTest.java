package CS.back.global.qa;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

class QaMutationEnvironmentGuardTest {
    private MockEnvironment approvedEnvironment() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("qa-mutation");
        return environment
                .withProperty("spring.datasource.url", "jdbc:mysql://mysql:3306/booster_qa_mutation")
                .withProperty("spring.data.mongodb.uri", "mongodb://mutation@mongo:27017/booster_qa_mutation")
                .withProperty("spring.data.mongodb.database", "booster_qa_mutation")
                .withProperty("qa-mutation.s3.endpoint", "http://s3mock:9090")
                .withProperty("aws.s3-bucket", "booster-qa-mutation")
                .withProperty("qa-mutation.s3.namespace-prefix", "qa-mutation")
                .withProperty("spring.mail.host", "mailpit")
                .withProperty("spring.mail.port", "1025")
                .withProperty("qa-mutation.compose-project", "booster-qa-mutation")
                .withProperty("qa-mutation.namespace", "booster-qa-mutation")
                .withProperty("qa-mutation.enabled", "true")
                .withProperty("app.oauth2.enabled", "false")
                .withProperty("spring.task.scheduling.enabled", "false")
                .withProperty("backfill.event-session-views", "false")
                .withProperty("backfill.booth-session-views", "false")
                .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
                .withProperty("spring.jpa.properties.hibernate.hbm2ddl.auto", "validate")
                .withProperty("spring.jpa.properties.jakarta.persistence.schema-generation.database.action", "none")
                .withProperty("spring.sql.init.mode", "never")
                .withProperty("spring.jpa.generate-ddl", "false")
                .withProperty("spring.data.mongodb.auto-index-creation", "false")
                .withProperty("spring.flyway.enabled", "false")
                .withProperty("spring.liquibase.enabled", "false")
                .withProperty("mysql.app-username", "mutation-user")
                .withProperty("mysql.app-password", "opaque")
                .withProperty("mongo.app-username", "mutation-user")
                .withProperty("mongo.app-password", "opaque")
                .withProperty("jwt.secret", "opaque")
                .withProperty("qa.mail-from", "qa-mutation@example.test")
                .withProperty("s3mock.access-key", "opaque")
                .withProperty("s3mock.secret-key", "opaque")
                .withProperty("qa-mutation.event-ownership.manifest-hmac-key", "opaque");
    }

    private QaMutationEnvironmentGuard guard(MockEnvironment environment) {
        QaMutationEnvironmentGuard guard = new QaMutationEnvironmentGuard();
        guard.setEnvironment(environment);
        return guard;
    }

    @Test void approvedMutationEnvironmentIsAccepted() {
        assertDoesNotThrow(() -> guard(approvedEnvironment()).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void missingRequiredSecretFailsClosed() {
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("jwt.secret", "")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void externalDatabaseOrWrongComposeProjectFailsClosed() {
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.datasource.url", "jdbc:mysql://production:3306/booster")).postProcessBeanFactory(new DefaultListableBeanFactory()));
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("qa-mutation.compose-project", "booster-qa-e2e")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void mixedProfileOrStorageNamespaceFailsClosed() {
        MockEnvironment mixed = approvedEnvironment();
        mixed.setActiveProfiles("qa-mutation", "qa-e2e");
        assertThrows(IllegalStateException.class, () -> guard(mixed).postProcessBeanFactory(new DefaultListableBeanFactory()));
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("qa-mutation.s3.namespace-prefix", "qa-e2e")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void ambientAwsCredentialPropertyFailsClosed() {
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("AWS_ACCESS_KEY_ID", "must-not-be-used")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void validateDdlAutoAndDisabledSqlInitAreAccepted() {
        assertDoesNotThrow(() -> guard(approvedEnvironment()).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void mutatingDdlAutoIsRejectedBeforeBeanInitialization() {
        for (String ddl : new String[] {"update", "create", "create-drop"}) {
            assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.jpa.hibernate.ddl-auto", ddl)).postProcessBeanFactory(new DefaultListableBeanFactory()));
        }
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.jpa.properties.hibernate.hbm2ddl.auto", "update")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void enabledSqlInitOrSchemaMigrationIsRejected() {
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.sql.init.mode", "always")).postProcessBeanFactory(new DefaultListableBeanFactory()));
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.sql.init.mode", "embedded")).postProcessBeanFactory(new DefaultListableBeanFactory()));
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.flyway.enabled", "true")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void enabledOauthOrSchedulingStillFailsClosed() {
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("app.oauth2.enabled", "true")).postProcessBeanFactory(new DefaultListableBeanFactory()));
        assertThrows(IllegalStateException.class, () -> guard(approvedEnvironment().withProperty("spring.task.scheduling.enabled", "true")).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

    @Test void environmentAwareHookRunsBeforeBeanFactoryPostProcessing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(approvedEnvironment());
            context.register(QaMutationEnvironmentGuard.class);
            assertDoesNotThrow(context::refresh);
        }
    }
}
