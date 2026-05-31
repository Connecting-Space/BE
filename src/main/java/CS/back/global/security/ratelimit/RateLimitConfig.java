package CS.back.global.security.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    @Bean
    public RateLimitFilter rateLimitFilter(
            RateLimitProperties properties, RateLimitGuard rateLimitGuard, ObjectMapper objectMapper) {
        return new RateLimitFilter(properties, rateLimitGuard, objectMapper);
    }
}
