package CS.back.domain.booth.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 부스 갤러리 저장 순서. {@code existing} 은 기존 S3 URL, {@code new} 는 멀티파트 파일 인덱스(0부터).
 */
@Getter
@Setter
public class GalleryOrderItemDto {

    /** "existing" | "new" */
    private String type;

    /** type=existing 일 때 */
    private String url;

    /** type=new 일 때, titleImage 멀티파트 배열 인덱스 */
    private Integer fileIndex;
}
