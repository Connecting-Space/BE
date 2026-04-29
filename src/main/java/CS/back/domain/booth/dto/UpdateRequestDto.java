package CS.back.domain.booth.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRequestDto {

    private String name;
    private String title;
    private String description;
    private String link;

    /**
     * 멀티파트에 새 이미지가 없을 때만 사용.
     * true: 클라이언트 갤러리가 비어 있어 기존 이미지를 모두 제거.
     * false/null: 텍스트만 수정 등 — 기존 이미지 유지.
     */
    private Boolean clearGallery;

    @NotNull(message = "콘텐츠 권리 동의는 필수입니다.")
    private Boolean contentPolicyAgreed;

    @NotBlank(message = "동의 버전은 필수입니다.")
    private String consentVersion;
}
