package CS.back.domain.member.dto;

import CS.back.domain.member.entity.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MemberUpdateRequestDto {

    /** 일반(LOCAL) 회원 프로필 저장 시 현재 비밀번호 확인용 (변경 아님) */
    private String currentPassword;

    @NotBlank(message = "이름은 필수 항목입니다.")
    private String name;

    @NotBlank(message = "주소는 필수 항목입니다.")
    private String address;

    @NotNull(message = "성별은 필수 항목입니다.")
    private Gender gender;

    @NotBlank(message = "생년월일은 필수 항목입니다.")
    private String birthday;
}
