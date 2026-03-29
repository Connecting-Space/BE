package CS.back.domain.member.dto;

import CS.back.domain.member.entity.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MemberOnboardingRequestDto {

    /** 비어 있으면 기존 이름 유지 */
    @Size(max = 100)
    private String name;

    @NotBlank(message = "주소는 필수 항목입니다.")
    private String address;

    @NotNull(message = "성별은 필수 항목입니다.")
    private Gender gender;

    @NotBlank(message = "생년월일은 필수 항목입니다.")
    private String birthday;
}
