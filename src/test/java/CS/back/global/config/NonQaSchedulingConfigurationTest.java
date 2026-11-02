package CS.back.global.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class NonQaSchedulingConfigurationTest {
    @Test void qaProfilesDoNotEnableSchedulingConfiguration() {
        for (String profile : new String[] {"qa-e2e", "qa-mutation"}) {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().setActiveProfiles(profile);
                context.register(NonQaSchedulingConfiguration.class);
                context.refresh();
                assertFalse(context.containsBean("nonQaSchedulingConfiguration"));
            }
        }
    }

    @Test void nonQaProfileStillEnablesSchedulingConfiguration() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("local");
            context.register(NonQaSchedulingConfiguration.class);
            context.refresh();
            assertTrue(context.containsBean("nonQaSchedulingConfiguration"));
        }
    }
}
