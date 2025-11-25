package CS.back.global.S3.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class S3ResponseDto {
    private String message;   // 업로드/삭제 성공 메시지
    private String url;       // 업로드된 이미지 URL
    private String fileName;  // 파일명
    private String error;     // 에러 메시지
}
