package CS.back.domain.booth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRequestDto {

    private String name;
    private String title;
    private String teamNumber;
    private String description;
    private String link;

    /** null이면 기존 링크 유지, 배열이면 전체 교체(빈 배열이면 모두 삭제) */
    @Valid
    private List<LinkDto> links;

    /**
     * 멀티파트에 새 이미지가 없을 때만 사용.
     * true: 클라이언트 갤러리가 비어 있어 기존 이미지를 모두 제거.
     * false/null: 텍스트만 수정 등 — 기존 이미지 유지.
     */
    private Boolean clearGallery;

    /**
     * 갤러리 최종 순서(대표=첫 항목). 새 파일은 멀티파트와 fileIndex로 매칭.
     * null이면 하위 호환: thumbnail/images 또는 멀티파트만 업로드한 경우로 처리.
     */
    private List<GalleryOrderItemDto> galleryOrder;

    /** @deprecated galleryOrder 사용. galleryOrder가 null일 때만 fallback */
    private String thumbnail;

    /** @deprecated galleryOrder 사용 */
    private List<String> images;

    @NotNull(message = "콘텐츠 권리 동의는 필수입니다.")
    private Boolean contentPolicyAgreed;

    @NotBlank(message = "동의 버전은 필수입니다.")
    private String consentVersion;
}
