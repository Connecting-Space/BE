package CS.back.global.qa;

import java.util.Set;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** qa-e2e bean 생성 전에 위험한 연결 대상을 fail-closed로 차단한다. 실제 리소스 상태는 별도 attestation이 증명한다. */
@Component
@Profile("qa-e2e")
public class QaE2eEnvironmentGuard implements BeanFactoryPostProcessor, EnvironmentAware {
    private Environment environment;

    /**
     * BeanFactoryPostProcessor는 일반 Bean보다 먼저 인스턴스화된다. 따라서
     * 생성자 주입 대신 EnvironmentAware 콜백을 사용하고, 콜백 누락은 검증 실패로 처리한다.
     */
    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException { validate(); }

    private void validate() {
        if (environment == null) fail("Spring Environment is unavailable");
        Set<String> profiles = Set.of(environment.getActiveProfiles());
        String jdbcUrl = property("spring.datasource.url");
        String mongoUri = property("spring.data.mongodb.uri");
        String mongoDatabase = property("spring.data.mongodb.database");
        String endpoint = property("qa-e2e.s3.endpoint");
        String bucket = property("aws.s3-bucket");
        String prefix = property("qa-e2e.s3.namespace-prefix");
        String mailHost = property("spring.mail.host");
        String composeProject = property("qa-e2e.fixture-seed.compose-project");
        int mailPort = environment.getProperty("spring.mail.port", Integer.class, 0);
        if (!profiles.equals(Set.of("qa-e2e"))) fail("qa-e2e profile must be active alone");
        if (!jdbcUrl.contains("//mysql:3306/booster_qa_e2e")) fail("unexpected QA MySQL target");
        if (!mongoUri.contains("@mongo:27017/booster_qa_e2e") || !"booster_qa_e2e".equals(mongoDatabase)) fail("unexpected QA Mongo target");
        if (!"http://s3mock:9090".equals(endpoint) || !"booster-qa-e2e".equals(bucket) || !"qa-e2e".equals(prefix)) fail("unexpected QA storage target");
        if (!"mailpit".equals(mailHost) || mailPort != 1025) fail("unexpected QA SMTP target");
        if (!composeProject.isEmpty() && !"booster-qa-e2e".equals(composeProject)) fail("unexpected QA Compose project marker");
        if (environment.getProperty("app.oauth2.enabled", Boolean.class, true) || environment.getProperty("spring.task.scheduling.enabled", Boolean.class, true)) fail("OAuth or scheduler is enabled in qa-e2e");
        if (System.getenv("AWS_ACCESS_KEY") != null || System.getenv("AWS_SECRET_ACCESS_KEY") != null) fail("AWS credential fallback is forbidden in qa-e2e");
    }
    private String property(String key) { return environment.getProperty(key, ""); }
    private static void fail(String reason) { throw new IllegalStateException("qa-e2e environment guard rejected configuration: " + reason); }
}
