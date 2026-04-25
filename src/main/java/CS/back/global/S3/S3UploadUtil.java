package CS.back.global.S3;

import CS.back.global.S3.service.S3AsyncService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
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

    /**
     * S3 키는 ASCII만 사용(한글 제목·경로에 의한 PutObject 400 방지). prefix는 보통 {@code event_images/m-123} 형태.
     */
    public static String buildObjectKey(String prefix, MultipartFile file) {
        String safePrefix = normalizePathPrefix(prefix);
        String safeBase = sanitizeOriginalFilename(file.getOriginalFilename());
        String unique = System.currentTimeMillis() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return safePrefix + "/" + unique + "_" + safeBase;
    }

    public static String normalizePathPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "uploads";
        }
        String p = prefix.trim().replace('\\', '/');
        String[] parts = p.split("/");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            String seg = part.replaceAll("[^a-zA-Z0-9._-]", "_");
            if (seg.isBlank() || seg.chars().allMatch(c -> c == '_')) {
                seg = "p";
            }
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(seg);
        }
        return sb.length() > 0 ? sb.toString() : "uploads";
    }

    public static String sanitizeOriginalFilename(String original) {
        if (original == null || original.isBlank()) {
            return "file";
        }
        String name = original;
        int cut = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (cut >= 0) {
            name = name.substring(cut + 1);
        }
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank()) {
            return "file";
        }
        return name.length() > 200 ? name.substring(0, 200) : name;
    }

    @Async
    public CompletableFuture<String> uploadAsync(MultipartFile file, String prefix, String defaultUrl) {
        if (file == null || file.isEmpty()) {
            return CompletableFuture.completedFuture(defaultUrl);
        }

        try {
            String fileName = buildObjectKey(prefix, file);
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
            String fileName = buildObjectKey(prefix, file);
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
