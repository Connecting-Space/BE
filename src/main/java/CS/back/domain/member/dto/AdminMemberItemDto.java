package CS.back.domain.member.dto;

import CS.back.domain.member.entity.Gender;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminMemberItemDto {
    private Long id;
    private String email;
    private String signupDedupKey;
    private String oauthProvider;
    private String oauthProviderId;
    private String name;
    private String address;
    private Gender gender;
    private String birthday;
    private boolean profileCompleted;
    private String profileImageUrl;
    private String role;
    private String termsAgreedAt;
    private String privacyPolicyAgreedAt;
    private String createdAt;
    private String updatedAt;
}
