package CS.back.domain.member.dto;

import CS.back.domain.member.entity.Gender;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MemberInfoResponseDto {
    private Long id;
    private String email;
    private String name;
    private String address;
    private Gender gender;
    private String birthday;
    private boolean profileCompleted;
    private String profileImageUrl;
    private String role;
    private String createdAt;
    private String updatedAt;
    /** {@code LOCAL} 또는 소셜 제공자명. null 이면 일반(LOCAL) 회원으로 간주. */
    private String oauthProvider;
}
