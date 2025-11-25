package CS.back.global.S3;

import CS.back.global.S3.service.S3AsyncService;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class S3UploadUtil {

    private final S3AsyncService s3AsyncService;

    public S3UploadUtil(S3AsyncService s3AsyncService) {
        this.s3AsyncService = s3AsyncService;
    }

    @Async
    public CompletableFuture<String> uploadAsync(MultipartFile file, String prefix, String defaultUrl) {
        if (file == null || file.isEmpty()) {
            return CompletableFuture.completedFuture(defaultUrl);
        }

        try {
            String fileName = prefix + "_" + System.currentTimeMillis() + "_" + file.getOriginalFilename();
            return s3AsyncService.uploadFile(fileName, file.getBytes(), file.getContentType());
        } catch (IOException e) {
            CompletableFuture<String> failed = new CompletableFuture<>();
            failed.completeExceptionally(e);
            return failed;
        }
    }

    public String uploadSync(MultipartFile file, String prefix, String defaultUrl) {
        if (file == null || file.isEmpty()) return defaultUrl;
        try {
            String fileName = prefix + "_" + System.currentTimeMillis() + "_" + file.getOriginalFilename();
            return s3AsyncService.uploadFile(fileName, file.getBytes(), file.getContentType()).get();
        } catch (Exception e) {
            throw new RuntimeException("파일 업로드 실패: " + e.getMessage(), e);
        }
    }
}
