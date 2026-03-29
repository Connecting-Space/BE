package CS.back.domain.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MemberSignUpResponseDto {
    private String email;
    private String name;
    /** 업로드한 경우 S3 URL, 없으면 null */
    private String profileImageUrl;
}
