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
    private String role;
    private String createdAt;
    private String updatedAt;
}
