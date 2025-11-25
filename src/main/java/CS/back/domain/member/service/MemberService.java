package CS.back.domain.member.service;

import CS.back.domain.member.dto.EmailCheckResponseDto;
import CS.back.domain.member.dto.EmailVerificationDto;
import CS.back.domain.member.dto.EmailVerificationRequestDto;
import CS.back.domain.member.dto.EmailVerificationResponseDto;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import CS.back.domain.member.dto.MemberUpdateRequestDto;
import CS.back.domain.member.dto.TempPasswordRequestDto;
import CS.back.domain.member.dto.TempPasswordResponseDto;

public interface MemberService {
    MemberSignUpResponseDto signUp(MemberSignUpRequestDto requestDto);
    MemberSignUpResponseDto adminSignUp(MemberSignUpRequestDto requestDto);
    EmailCheckResponseDto checkEmail(String email);
    MemberInfoResponseDto getMemberInfoById(Long memberId);
    MemberInfoResponseDto updateUserInfo(Long memberId, MemberUpdateRequestDto requestDto);
    TempPasswordResponseDto sendTempPassword(TempPasswordRequestDto requestDto);
    EmailVerificationResponseDto sendEmailVerificationCode(EmailVerificationRequestDto requestDto);
    EmailVerificationResponseDto verifyEmailCode(EmailVerificationDto requestDto);
    boolean isAdmin(Long memberId);
}
