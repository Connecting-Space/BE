package CS.back.global.S3;

import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import java.time.Duration;
import software.amazon.awssdk.regions.Region;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient;
import software.amazon.awssdk.services.s3.S3AsyncClient;

@Configuration
public class S3AsyncConfig {

    @Value("${aws.access-key:}")
    private String accessKey;

    @Value("${aws.secret-key:}")
    private String secretKey;

    @Value("${aws.region}")
    private String region;

    @Bean
    public S3AsyncClient s3AsyncClient() {
        AwsCredentialsProvider credentialsProvider;

        if (accessKey != null && !accessKey.isEmpty()) {
            // 로컬 개발용 Access Key
            credentialsProvider = StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKey, secretKey)
            );
        } else {
            // EC2 또는 IAM Role 자동 인증
            credentialsProvider = DefaultCredentialsProvider.create();
        }

        return S3AsyncClient.builder()
                .region(Region.of(region))
                .credentialsProvider(credentialsProvider)
                .httpClientBuilder(NettyNioAsyncHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(10)))
                .build();
    }
}