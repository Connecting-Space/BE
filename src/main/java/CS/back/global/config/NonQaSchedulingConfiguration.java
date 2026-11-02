package CS.back.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@Profile("!qa-e2e & !qa-mutation")
@EnableScheduling
public class NonQaSchedulingConfiguration { }
