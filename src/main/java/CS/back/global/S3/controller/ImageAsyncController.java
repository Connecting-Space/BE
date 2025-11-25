package CS.back.global.S3.controller;

import CS.back.global.S3.dto.S3ResponseDto;
import CS.back.global.S3.service.S3AsyncService;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/images")
public class ImageAsyncController {

    private final S3AsyncService s3AsyncService;

    public ImageAsyncController(S3AsyncService s3AsyncService) {
        this.s3AsyncService = s3AsyncService;
    }

    @PostMapping("/upload")
    public CompletableFuture<ResponseEntity<S3ResponseDto>> upload(@RequestParam("file") MultipartFile file) {
        try {
            String fileName = System.currentTimeMillis() + "_" + file.getOriginalFilename();
            return s3AsyncService.uploadFile(fileName, file.getBytes(), file.getContentType())
                    .thenApply(url -> ResponseEntity.ok(
                            S3ResponseDto.builder()
                                    .message("Upload success")
                                    .url(url)
                                    .fileName(fileName)
                                    .build()
                    ));
        } catch (IOException e) {
            return CompletableFuture.completedFuture(
                    ResponseEntity.badRequest().body(
                            S3ResponseDto.builder()
                                    .message("Upload failed")
                                    .error(e.getMessage())
                                    .build()
                    )
            );
        }
    }

    @DeleteMapping("/delete")
    public CompletableFuture<ResponseEntity<S3ResponseDto>> delete(@RequestParam("fileName") String fileName) {
        return s3AsyncService.deleteFile(fileName)
                .thenApply(v -> ResponseEntity.ok(
                        S3ResponseDto.builder()
                                .message("Delete success")
                                .fileName(fileName)
                                .build()
                ))
                .exceptionally(ex -> ResponseEntity.badRequest().body(
                        S3ResponseDto.builder()
                                .message("Delete failed")
                                .error(ex.getMessage())
                                .build()
                ));
    }
}
