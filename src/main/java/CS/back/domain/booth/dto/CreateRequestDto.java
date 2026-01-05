package CS.back.domain.booth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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

    @NotEmpty(message = "부스 설명은 필수로 입력해야 합니다.")
    private String description;

    @Valid
    private List<LinkDto> links;
}
