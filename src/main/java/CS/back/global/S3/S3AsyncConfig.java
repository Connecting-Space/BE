package CS.back.global.S3;

import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;

@Configuration
public class S3AsyncConfig {
    @Value("${aws.access-key:}") private String accessKey;
    @Value("${aws.secret-key:}") private String secretKey;
    @Value("${aws.region}") private String region;
    @Value("${qa-e2e.enabled:false}") private boolean qaE2e;
    @Value("${qa-e2e.s3.endpoint:}") private String qaEndpoint;
    @Value("${qa-mutation.enabled:false}") private boolean qaMutation;
    @Value("${qa-mutation.s3.endpoint:}") private String mutationEndpoint;

    @Bean
    public S3AsyncClient s3AsyncClient() {
        AwsCredentialsProvider credentialsProvider;
        if (qaE2e && qaMutation) throw new IllegalStateException("qa-e2e and qa-mutation storage modes cannot be enabled together");
        if (qaE2e || qaMutation) {
            String endpoint = qaE2e ? qaEndpoint : mutationEndpoint;
            if (!StringUtils.hasText(endpoint) || !StringUtils.hasText(accessKey) || !StringUtils.hasText(secretKey)) {
                throw new IllegalStateException("QA S3 endpoint 또는 전용 credential이 비어 있습니다.");
            }
            credentialsProvider = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
            var builder = S3AsyncClient.builder().region(Region.of(region)).endpointOverride(URI.create(endpoint))
                    .forcePathStyle(true).credentialsProvider(credentialsProvider)
                    .httpClientBuilder(NettyNioAsyncHttpClient.builder().connectionTimeout(Duration.ofSeconds(10)));
            // 조건부 생성은 응답 유실 뒤 동일 key 자동 재시도가 412의 의미를 흐리지 않도록
            // qa-mutation client에서만 재시도를 비활성화한다.
            if (qaMutation) {
                builder.overrideConfiguration(ClientOverrideConfiguration.builder()
                        .retryPolicy(policy -> policy.numRetries(0))
                        .build());
            }
            return builder.build();
        }
        if (StringUtils.hasText(accessKey)) {
            credentialsProvider = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
        } else {
            credentialsProvider = DefaultCredentialsProvider.create();
        }
        return S3AsyncClient.builder().region(Region.of(region)).credentialsProvider(credentialsProvider)
                .httpClientBuilder(NettyNioAsyncHttpClient.builder().connectionTimeout(Duration.ofSeconds(10))).build();
    }
}
