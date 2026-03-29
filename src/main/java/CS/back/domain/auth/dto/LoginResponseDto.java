package CS.back.domain.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponseDto {
    private String email;
    private String name;
    /** 프로필 이미지 URL. 없으면 null */
    private String profileImageUrl;
}
