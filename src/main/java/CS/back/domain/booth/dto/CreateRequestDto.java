package CS.back.domain.booth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateRequestDto {

    @NotBlank(message = "부스 운영자 이름은 필수로 입력해야 합니다.")
    private String name;

    @NotBlank(message = "부스 제목은 필수로 입력해야 합니다.")
    private String title;

    private String teamNumber;

    @NotEmpty(message = "부스 설명은 필수로 입력해야 합니다.")
    private String description;

    @Valid
    private List<LinkDto> links;

    @NotNull(message = "콘텐츠 권리 동의는 필수입니다.")
    private Boolean contentPolicyAgreed;

    @NotBlank(message = "동의 버전은 필수입니다.")
    private String consentVersion;
}
