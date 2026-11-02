package CS.back.global.qa.local;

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

/** Fail-closed profile boundary for a separately observed LOCAL_ISOLATED_QA target. */
@Component
@Profile("qa-local-mutation")
public class QaLocalMutationEnvironmentGuard implements BeanFactoryPostProcessor, EnvironmentAware, PriorityOrdered {
    private Environment environment;
    @Override public void setEnvironment(Environment environment) { this.environment = environment; }
    @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE; }
    @Override public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException { validate(); }

    private void validate() {
        if (environment == null || !Set.of(environment.getActiveProfiles()).equals(Set.of("qa-local-mutation"))) fail("qa-local-mutation profile must be active alone");
        if (!Boolean.TRUE.equals(environment.getProperty("qa-local-mutation.enabled", Boolean.class, false))) fail("local target must be explicitly enabled");
        if (!environment.getProperty("spring.datasource.url", "").contains("//mysql:3306/booster_local_qa_")) fail("unexpected local MySQL target");
        if (!"validate".equalsIgnoreCase(environment.getProperty("spring.jpa.hibernate.ddl-auto", ""))) fail("Hibernate ddl-auto must be validate");
        if (!"never".equalsIgnoreCase(environment.getProperty("spring.sql.init.mode", ""))) fail("SQL initialization is forbidden");
        if (environment.getProperty("spring.jpa.generate-ddl", Boolean.class, false) || environment.getProperty("spring.flyway.enabled", Boolean.class, false) || environment.getProperty("spring.liquibase.enabled", Boolean.class, false)) fail("schema mutation is forbidden");
        for (String property : Set.of("mysql.app-username", "mysql.app-password", "jwt.secret", "qa-local-mutation.event-ownership.manifest-hmac-key",
                "qa-local-mutation.target.target-id", "qa-local-mutation.target.docker-context", "qa-local-mutation.target.engine-id", "qa-local-mutation.target.compose-project",
                "qa-local-mutation.target.network-id", "qa-local-mutation.target.be-container-id", "qa-local-mutation.target.mysql-container-id", "qa-local-mutation.target.mysql-instance-id",
                "qa-local-mutation.target.mysql-database", "qa-local-mutation.target.schema-id", "qa-local-mutation.target.be-image-id")) {
            if (!StringUtils.hasText(environment.getProperty(property))) fail("required local target value is missing: " + property);
        }
    }
    private static void fail(String reason) { throw new IllegalStateException("qa-local-mutation environment guard rejected configuration: " + reason); }
}
