package CS.back.global.S3;

import CS.back.global.S3.service.S3AsyncService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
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

    @Async
    public CompletableFuture<List<String>> uploadAsync(List<MultipartFile> files, String prefix, String defaultUrl) {
        if (files == null || files.isEmpty()) return CompletableFuture.completedFuture(Collections.emptyList());
        List<CompletableFuture<String>> futures = files.stream()
                .map(f -> uploadAsync(f, prefix, defaultUrl))
                .collect(Collectors.toList());
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        return all.thenApply(v -> futures.stream().map(CompletableFuture::join).toList());
    }

    public List<String> uploadSync(List<MultipartFile> files, String prefix, String defaultUrl) {
        if (files == null || files.isEmpty()) return Collections.emptyList();
        List<String> urls = new ArrayList<>();
        for (MultipartFile f : files) {
            urls.add(uploadSync(f, prefix, defaultUrl));
        }
        return urls;
    }
}
