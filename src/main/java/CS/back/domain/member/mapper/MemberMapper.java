package CS.back.domain.member.mapper;

import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import CS.back.domain.member.entity.Member;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    private final PasswordEncoder passwordEncoder;

    public MemberMapper(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    /*
     * UserSignUpRequestDto를 User 엔티티로 변환
     *
     * 비밀번호 암호화를 포함한 변환 처리
     */
    public Member toEntity(MemberSignUpRequestDto requestDto) {
        String encodedPassword = passwordEncoder.encode(requestDto.getPassword());

        return Member.createMember(
                requestDto.getEmail(),
                encodedPassword,
                requestDto.getName(),
                requestDto.getAddress(),
                requestDto.getGender(),
                requestDto.getBirthday()
        );
    }

    public Member toAdminEntity(MemberSignUpRequestDto requestDto) {
        String encodedPassword = passwordEncoder.encode(requestDto.getPassword());

        return Member.createAdmin(
                requestDto.getEmail(),
                encodedPassword,
                requestDto.getName(),
                requestDto.getAddress(),
                requestDto.getGender(),
                requestDto.getBirthday()
        );
    }

    /*
     * User 엔티티를 UserSignUpResponseDto로 변환
     *
     * 회원가입 성공 시 사용자 ID만 반환
     */
    public MemberSignUpResponseDto toSignUpResponseDto(Member member) {
        return new MemberSignUpResponseDto(member.getEmail(), member.getName());
    }

    /*
     * User 엔티티를 UserInfoResponseDto로 변환
     *
     * 사용자 정보 조회 시 상세 정보 반환
     */
    public MemberInfoResponseDto toMemberInfoResponseDto(Member member) {
        return new MemberInfoResponseDto(
                member.getId(),
                member.getEmail(),
                member.getName(),
                member.getAddress(),
                member.getGender(),
                member.getBirthday(),
                member.getRole().name(),
                member.getCreatedAt().toString(),
                member.getUpdatedAt().toString()
        );
    }
}
