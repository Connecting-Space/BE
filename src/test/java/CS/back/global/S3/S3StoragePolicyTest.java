package CS.back.global.S3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.services.s3.S3AsyncClient;

public class S3StoragePolicyTest {
    @Test void nonQaKeepsExistingAwsKeyAndUrlExtraction() {
        S3StoragePolicy policy = new S3StoragePolicy(false, "", "");
        assertEquals("event_images/a.png", policy.uploadKey("event_images/a.png"));
        assertEquals("event_images/a.png", policy.keyFromUrlOrKey("https://bucket.s3.ap-northeast-2.amazonaws.com/event_images/a.png").orElseThrow());
        assertTrue(policy.managedUrlsIn("https://cdn.example/image.png https://bucket.s3.ap-northeast-2.amazonaws.com/event_images/a.png").contains("https://bucket.s3.ap-northeast-2.amazonaws.com/event_images/a.png"));
        assertEquals(1, policy.managedUrlsIn("https://cdn.example/image.png https://bucket.s3.ap-northeast-2.amazonaws.com/event_images/a.png").size());
    }
    @Test void qaPrefixesUploadsAndRejectsOutsideDelete() {
        S3StoragePolicy policy = new S3StoragePolicy(true, "http://s3mock:9090/booster-qa-e2e", "qa-e2e");
        String key = policy.uploadKey("event_images/a.png");
        assertEquals("qa-e2e/event_images/a.png", key);
        assertEquals("http://s3mock:9090/booster-qa-e2e/qa-e2e/event_images/a.png", policy.publicUrl(key));
        assertThrows(IllegalArgumentException.class, () -> policy.keyFromUrlOrKey("event_images/a.png"));
        assertThrows(IllegalArgumentException.class, () -> policy.keyFromUrlOrKey("qa-e2e/../outside.png"));
    }
    @Test void mutationQaUsesOnlyTheMutationBucketPrefix() {
        S3StoragePolicy policy = new S3StoragePolicy(false, "", "", true, "http://s3mock:9090/booster-qa-mutation", "qa-mutation");
        String key = policy.uploadKey("event_images/a.png");
        assertEquals("qa-mutation/event_images/a.png", key);
        assertEquals("http://s3mock:9090/booster-qa-mutation/qa-mutation/event_images/a.png", policy.publicUrl(key));
        assertThrows(IllegalArgumentException.class, () -> policy.keyFromUrlOrKey("qa-e2e/event_images/a.png"));
    }
    @Test void twoQaModesCannotBeEnabledTogether() {
        assertThrows(IllegalStateException.class, () -> new S3StoragePolicy(true, "http://s3mock:9090/e2e", "qa-e2e", true, "http://s3mock:9090/mutation", "qa-mutation"));
    }

    @Test void springSelectsTheValueConstructorAndKeepsTheTestConstructor() throws NoSuchMethodException {
        assertNotNull(S3StoragePolicy.class.getConstructor(boolean.class, String.class, String.class, boolean.class, String.class, String.class).getAnnotation(Autowired.class));
        assertNull(S3StoragePolicy.class.getConstructor(boolean.class, String.class, String.class).getAnnotation(Autowired.class));
        assertEquals("event_images/a.png", new S3StoragePolicy(false, "", "").uploadKey("event_images/a.png"));
    }

    @Test void mutationContextCreatesThePolicyWithoutAnS3Client() {
        runner(
                "qa-mutation.enabled=true",
                "qa-mutation.s3.public-url=http://s3mock:9090/booster-qa-mutation",
                "qa-mutation.s3.namespace-prefix=qa-mutation",
                "qa-e2e.enabled=false")
                .run(context -> {
                    assertThat(context).hasSingleBean(S3StoragePolicy.class);
                    assertThat(context).doesNotHaveBean(S3AsyncClient.class);
                    S3StoragePolicy policy = context.getBean(S3StoragePolicy.class);
                    String key = policy.uploadKey("event_images/a.png");
                    assertEquals("qa-mutation/event_images/a.png", key);
                    assertEquals("http://s3mock:9090/booster-qa-mutation/qa-mutation/event_images/a.png", policy.publicUrl(key));
                });
    }

    @Test void qaE2eContextKeepsTheDesktopS3MockPrefix() {
        runner(
                "qa-e2e.enabled=true",
                "qa-e2e.s3.public-url=http://s3mock:9090/booster-qa-e2e",
                "qa-e2e.s3.namespace-prefix=qa-e2e",
                "qa-mutation.enabled=false")
                .run(context -> {
                    assertThat(context).hasSingleBean(S3StoragePolicy.class);
                    assertEquals("qa-e2e/event_images/a.png", context.getBean(S3StoragePolicy.class).uploadKey("event_images/a.png"));
                });
    }

    @Test void defaultProfileKeepsUnscopedAwsKeys() {
        runner().run(context -> {
            assertThat(context).hasSingleBean(S3StoragePolicy.class);
            S3StoragePolicy policy = context.getBean(S3StoragePolicy.class);
            assertEquals("event_images/a.png", policy.uploadKey("event_images/a.png"));
            assertEquals("event_images/a.png", policy.keyFromUrlOrKey("https://bucket.s3.ap-northeast-2.amazonaws.com/event_images/a.png").orElseThrow());
        });
    }

    @Test void missingQaPrefixStillFailsClosed() {
        runner("qa-mutation.enabled=true", "qa-e2e.enabled=false").run(context -> assertThat(context).hasFailed());
    }

    private static ApplicationContextRunner runner(String... properties) {
        return new ApplicationContextRunner().withUserConfiguration(S3StoragePolicy.class).withPropertyValues(properties);
    }
}
