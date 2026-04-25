package CS.back.global.S3.service;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.*;

@Slf4j
@Service
public class S3AsyncService {

    private final S3AsyncClient s3AsyncClient;
    private final Region region;

    @Value("${aws.s3-bucket}")
    private String bucketName;

    public S3AsyncService(S3AsyncClient s3AsyncClient,
                          @Value("${aws.region}") String region) {
        this.s3AsyncClient = s3AsyncClient;
        this.region = Region.of(region);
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
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(fileName)
                .contentType(ct)
                .contentDisposition("inline")
                .build();

        return s3AsyncClient.putObject(request, AsyncRequestBody.fromByteBuffer(ByteBuffer.wrap(fileData)))
                .thenApply(resp -> {
                    if (resp.sdkHttpResponse().isSuccessful()) {
                        return String.format("https://%s.s3.%s.amazonaws.com/%s", bucketName, region.id(), fileName);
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

    /**
     * 단일 파일 삭제 (비동기)
     */
    public CompletableFuture<Void> deleteFile(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        String key =
                keyOrUrl.contains(".amazonaws.com/") ? extractFileKey(keyOrUrl) : keyOrUrl.trim();
        if (key == null || key.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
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
        ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                .bucket(bucketName)
                .prefix(folderPath)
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
            String oldKey = extractFileKey(existingFileUrl);
            deleteFuture = deleteFile(oldKey);
        }

        return deleteFuture.thenCompose(v ->
                uploadFile(newFileName, newFileData, contentType)
        );
    }

    public String extractFileKey(String imageUrl) {
        if (imageUrl == null || !imageUrl.contains(".amazonaws.com/")) {
            return imageUrl != null ? imageUrl.trim() : null;
        }
        return imageUrl.substring(imageUrl.indexOf(".amazonaws.com/") + ".amazonaws.com/".length());
    }
}
