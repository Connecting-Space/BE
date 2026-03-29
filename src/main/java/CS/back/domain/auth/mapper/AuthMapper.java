package CS.back.domain.auth.mapper;

import CS.back.domain.auth.dto.LoginResponseDto;

import CS.back.domain.member.entity.Member;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    /*
     * User 엔티티를 UserLoginResponseDto로 변환
     */
    public LoginResponseDto toLoginResponseDto(Member member) {
        return new LoginResponseDto(
                member.getEmail(),
                member.getName(),
                member.getProfileImageUrl());
    }

}
