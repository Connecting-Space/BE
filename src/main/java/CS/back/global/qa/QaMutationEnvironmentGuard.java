package CS.back.global.qa;

import java.util.Set;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Mutation QA 전용 연결 대상과 Secret 구성을 Bean 생성 전에 fail-closed로 검증한다. */
@Component
@Profile("qa-mutation")
public class QaMutationEnvironmentGuard implements BeanFactoryPostProcessor, EnvironmentAware, PriorityOrdered {
    private static final String PROJECT = "booster-qa-mutation";
    private static final String DATABASE = "booster_qa_mutation";
    private static final String BUCKET = "booster-qa-mutation";
    private static final String PREFIX = "qa-mutation";
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) { this.environment = environment; }

    @Override
    public int getOrder() { return Ordered.HIGHEST_PRECEDENCE; }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException { validate(); }

    private void validate() {
        if (environment == null) fail("Spring Environment is unavailable");
        if (!Set.of(environment.getActiveProfiles()).equals(Set.of("qa-mutation"))) fail("qa-mutation profile must be active alone");
        String jdbcUrl = property("spring.datasource.url");
        String mongoUri = property("spring.data.mongodb.uri");
        if (!jdbcUrl.contains("//mysql:3306/" + DATABASE)) fail("unexpected Mutation MySQL target");
        if (!mongoUri.contains("@mongo:27017/" + DATABASE) || !DATABASE.equals(property("spring.data.mongodb.database"))) fail("unexpected Mutation Mongo target");
        if (!"http://s3mock:9090".equals(property("qa-mutation.s3.endpoint")) || !BUCKET.equals(property("aws.s3-bucket")) || !PREFIX.equals(property("qa-mutation.s3.namespace-prefix"))) fail("unexpected Mutation storage target");
        if (!"mailpit".equals(property("spring.mail.host")) || environment.getProperty("spring.mail.port", Integer.class, 0) != 1025) fail("unexpected Mutation SMTP target");
        if (!PROJECT.equals(property("qa-mutation.compose-project")) || !PROJECT.equals(property("qa-mutation.namespace"))) fail("unexpected Mutation namespace or Compose project marker");
        if (!Boolean.TRUE.equals(environment.getProperty("qa-mutation.enabled", Boolean.class, false))) fail("qa-mutation must be explicitly enabled");
        if (environment.getProperty("app.oauth2.enabled", Boolean.class, true) || environment.getProperty("spring.task.scheduling.enabled", Boolean.class, true)) fail("OAuth or scheduler is enabled in qa-mutation");
        if (environment.getProperty("backfill.event-session-views", Boolean.class, true) || environment.getProperty("backfill.booth-session-views", Boolean.class, true)) fail("backfill is enabled in qa-mutation");
        if (!"validate".equalsIgnoreCase(property("spring.jpa.hibernate.ddl-auto"))) fail("qa-mutation Hibernate ddl-auto must be validate");
        rejectUnlessAbsentOr(property("spring.jpa.properties.hibernate.hbm2ddl.auto"), "validate", "qa-mutation Hibernate hbm2ddl.auto must be validate");
        rejectUnlessAbsentOr(property("spring.jpa.properties.jakarta.persistence.schema-generation.database.action"), "none", "qa-mutation schema generation must stay none");
        rejectUnlessAbsentOr(property("spring.jpa.properties.javax.persistence.schema-generation.database.action"), "none", "qa-mutation schema generation must stay none");
        if (!"never".equalsIgnoreCase(property("spring.sql.init.mode"))) fail("qa-mutation SQL init must be never");
        if (environment.getProperty("spring.jpa.generate-ddl", Boolean.class, false)) fail("qa-mutation generate-ddl is forbidden");
        if (environment.getProperty("spring.data.mongodb.auto-index-creation", Boolean.class, true)) fail("qa-mutation Mongo index creation is forbidden");
        if (environment.getProperty("spring.flyway.enabled", Boolean.class, false) || environment.getProperty("spring.liquibase.enabled", Boolean.class, false)) fail("qa-mutation schema migration is forbidden");
        for (String secret : Set.of("mysql.app-username", "mysql.app-password", "mongo.app-username", "mongo.app-password", "jwt.secret", "qa.mail-from", "s3mock.access-key", "s3mock.secret-key", "qa-mutation.event-ownership.manifest-hmac-key")) {
            if (!StringUtils.hasText(property(secret))) fail("required Mutation secret is missing: " + secret);
        }
        for (String key : Set.of("AWS_ACCESS_KEY", "AWS_SECRET_ACCESS_KEY", "AWS_ACCESS_KEY_ID")) {
            if (StringUtils.hasText(System.getenv(key)) || StringUtils.hasText(environment.getProperty(key))) fail("AWS credential fallback is forbidden in qa-mutation");
        }
    }

    private String property(String key) { return environment.getProperty(key, ""); }
    private static void rejectUnlessAbsentOr(String value, String allowed, String reason) {
        if (StringUtils.hasText(value) && !allowed.equalsIgnoreCase(value.trim())) fail(reason);
    }
    private static void fail(String reason) { throw new IllegalStateException("qa-mutation environment guard rejected configuration: " + reason); }
}
