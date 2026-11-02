package CS.back.global.S3.service;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

import CS.back.global.S3.S3StoragePolicy;
import CS.back.global.qa.MutationS3WriteAheadLedger;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.*;

@Slf4j
@Service
public class S3AsyncService {

    private final S3AsyncClient s3AsyncClient;
    private final S3StoragePolicy storagePolicy;
    private final String region;
    private final MutationS3WriteAheadLedger writeAheadLedger;

    @Value("${aws.s3-bucket}")
    private String bucketName;

    @Autowired
    public S3AsyncService(S3AsyncClient s3AsyncClient, S3StoragePolicy storagePolicy, @Value("${aws.region}") String region, ObjectProvider<MutationS3WriteAheadLedger> writeAheadLedgers) {
        this(s3AsyncClient, storagePolicy, region, writeAheadLedgers.getIfAvailable());
    }

    public S3AsyncService(S3AsyncClient s3AsyncClient, S3StoragePolicy storagePolicy, String region, MutationS3WriteAheadLedger writeAheadLedger) {
        this.s3AsyncClient = s3AsyncClient;
        this.storagePolicy = storagePolicy;
        this.region = region;
        this.writeAheadLedger = writeAheadLedger;
    }

    /**
     * 비동기 파일 업로드
     */
    @Async
    public CompletableFuture<String> uploadFile(String fileName, byte[] fileData, String contentType) {
        if (!StringUtils.hasText(bucketName)) {
            CompletableFuture<String> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IllegalStateException("aws.s3-bucket 설정이 비어 있습니다."));
            return failed;
        }
        String ct = StringUtils.hasText(contentType) ? contentType.trim() : "application/octet-stream";
        String objectKey = storagePolicy.uploadKey(fileName);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .contentType(ct)
                .contentDisposition("inline")
                // 모든 업로드 키는 timestamp + UUID로 버전이 바뀌므로 장기 캐시해도 안전하다.
                .cacheControl("public, max-age=31536000, immutable")
                .build();
        if (writeAheadLedger != null) {
            request = request.toBuilder().overrideConfiguration(configuration ->
                    configuration.putHeader("If-None-Match", "*")).build();
        }
        final PutObjectRequest finalRequest = request;
        AsyncRequestBody body = AsyncRequestBody.fromByteBuffer(ByteBuffer.wrap(fileData));
        if (writeAheadLedger != null) {
            try {
                return writeAheadLedger.putAfterDurableRecord(bucketName, objectKey, () -> s3AsyncClient.putObject(finalRequest, body))
                        .thenApply(resp -> storagePolicy.isQaE2e() ? storagePolicy.publicUrl(objectKey) : String.format("https://%s.s3.%s.amazonaws.com/%s", bucketName, region, objectKey))
                        .exceptionally(this::uploadFailure);
            } catch (RuntimeException rejected) {
                CompletableFuture<String> failed = new CompletableFuture<>();
                failed.completeExceptionally(rejected);
                return failed;
            }
        }

        return s3AsyncClient.putObject(finalRequest, body)
                .thenApply(resp -> {
                    if (resp.sdkHttpResponse().isSuccessful()) {
                        return storagePolicy.isQaE2e() ? storagePolicy.publicUrl(objectKey) : String.format("https://%s.s3.%s.amazonaws.com/%s", bucketName, region, objectKey);
                    } else {
                        throw new RuntimeException("S3 업로드 실패: " + resp.sdkHttpResponse().statusCode());
                    }
                })
                .exceptionally(ex -> {
                    Throwable cause = ex instanceof CompletionException ? ex.getCause() : ex;
                    if (cause instanceof S3Exception s3e) {
                        String code =
                                s3e.awsErrorDetails() != null ? s3e.awsErrorDetails().errorCode() : "unknown";
                        log.error(
                                "S3 PutObject 실패: status={}, errorCode={}, requestId={}, key={}",
                                s3e.statusCode(),
                                code,
                                s3e.requestId(),
                                fileName,
                                s3e);
                    } else {
                        log.error("S3 PutObject 실패: key={}", fileName, cause);
                    }
                    String msg = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
                    throw new RuntimeException("S3 업로드 중 오류 발생: " + msg, cause);
                });
    }

    private String uploadFailure(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        log.error("S3 PutObject 실패: {}", cause.getClass().getSimpleName());
        String message = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
        throw new RuntimeException("S3 업로드 중 오류 발생: " + message, cause);
    }

    /**
     * 단일 파일 삭제 (비동기)
     */
    public CompletableFuture<Void> deleteFile(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        String key;
        try { key = storagePolicy.keyFromUrlOrKey(keyOrUrl).orElse(null); }
        catch (IllegalArgumentException rejected) { return CompletableFuture.failedFuture(rejected); }
        if (key == null || key.isBlank()) return CompletableFuture.completedFuture(null);
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();

        return s3AsyncClient.deleteObject(request)
                .thenRun(() -> System.out.println("S3 삭제 성공: " + key))
                .exceptionally(ex -> {
                    System.err.println("S3 삭제 실패: " + ex.getMessage());
                    return null;
                });
    }

    /**
     * 여러 개의 파일 한 번에 삭제 (부분 실패도 로깅)
     */
    public CompletableFuture<Void> deleteFiles(List<String> fileKeys) {
        if (fileKeys == null || fileKeys.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        DeleteObjectsRequest deleteRequest = DeleteObjectsRequest.builder()
                .bucket(bucketName)
                .delete(Delete.builder()
                        .objects(fileKeys.stream()
                                .map(storagePolicy::keyFromUrlOrKey)
                                .flatMap(java.util.Optional::stream)
                                .map(key -> ObjectIdentifier.builder().key(key).build())
                                .collect(Collectors.toList()))
                        .build())
                .build();

        return s3AsyncClient.deleteObjects(deleteRequest)
                .thenAccept(response -> {
                    if (!response.errors().isEmpty()) {
                        response.errors().forEach(err ->
                                System.err.println("S3 부분 삭제 실패: " + err.key() + " - " + err.message()));
                    } else {
                        System.out.println("S3 다중 삭제 성공 (" + fileKeys.size() + "개)");
                    }
                })
                .exceptionally(ex -> {
                    System.err.println("S3 다중 삭제 중 예외 발생: " + ex.getMessage());
                    return null;
                });
    }

    /**
     * 특정 폴더 내 파일 목록 조회 (비동기)
     */
    public CompletableFuture<List<String>> listFilesInFolderAsync(String folderPath) {
        String scopedPrefix = storagePolicy.uploadKey(folderPath);
        ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                .bucket(bucketName)
                .prefix(scopedPrefix)
                .build();

        return s3AsyncClient.listObjectsV2(listRequest)
                .thenApply(response -> response.contents().stream()
                        .map(S3Object::key)
                        .collect(Collectors.toList()))
                .exceptionally(ex -> {
                    System.err.println("S3 폴더 목록 조회 실패: " + ex.getMessage());
                    return List.of();
                });
    }

    /**
     * 동기식 조회 (기존 코드 호환용, 내부적으로 async 호출)
     *  - 필요 시 BoardServiceImpl 등에서 호출 가능
     */
    public List<String> listFilesInFolder(String folderPath) {
        try {
            return listFilesInFolderAsync(folderPath).join();
        } catch (Exception e) {
            System.err.println("S3 폴더 목록 조회 중 오류 발생: " + e.getMessage());
            return List.of();
        }
    }

    /**
     * 기존 파일을 삭제 후 새 파일로 교체 (논블로킹 체인)
     */
    public CompletableFuture<String> updateFile(String existingFileUrl, String newFileName, byte[] newFileData, String contentType) {
        CompletableFuture<Void> deleteFuture = CompletableFuture.completedFuture(null);

        if (existingFileUrl != null && !existingFileUrl.isBlank()) {
            deleteFuture = deleteFile(existingFileUrl);
        }

        return deleteFuture.thenCompose(v ->
                uploadFile(newFileName, newFileData, contentType)
        );
    }

    public String extractFileKey(String imageUrl) {
        return storagePolicy.keyFromUrlOrKey(imageUrl).orElse(null);
    }

    public List<String> extractManagedUrls(String raw) {
        return storagePolicy.managedUrlsIn(raw);
    }

}
