package CS.back.qa.fixture;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** enabled=false가 기본값이므로 일반 qa-e2e 서버 기동은 fixture를 작성하지 않는다. */
@Configuration
@Profile("qa-e2e")
@EnableConfigurationProperties(QaE2eFixtureProperties.class)
public class QaE2eFixtureSeedRunner {
    @org.springframework.context.annotation.Bean
    @ConditionalOnProperty(prefix = "qa-e2e.fixture-seed", name = "enabled", havingValue = "true")
    ApplicationRunner qaE2eFixtureSeedApplicationRunner(
            QaE2eFixtureSeeder seeder, ConfigurableApplicationContext applicationContext) {
        return new ApplicationRunner() {
            @Override
            public void run(ApplicationArguments args) {
                seeder.seedOnce();
                // Fixture 생성이 성공한 경우에만 embedded web server를 닫아 one-shot 프로세스를 종료한다.
                // 실패 시 close하지 않아 Spring Boot가 실패 상태와 종료 코드를 보존한다.
                applicationContext.close();
            }
        };
    }
}
