package CS.back.domain.member.service;

import CS.back.domain.member.dto.EmailCheckResponseDto;
import CS.back.domain.member.dto.EmailVerificationDto;
import CS.back.domain.member.dto.EmailVerificationRequestDto;
import CS.back.domain.member.dto.EmailVerificationResponseDto;
import CS.back.domain.member.dto.MemberChangePasswordRequestDto;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberOnboardingRequestDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import CS.back.domain.member.dto.MemberUpdateRequestDto;
import CS.back.domain.member.dto.MemberWithdrawRequestDto;
import CS.back.domain.member.dto.TempPasswordRequestDto;
import CS.back.domain.member.dto.TempPasswordResponseDto;
import org.springframework.web.multipart.MultipartFile;

public interface MemberService {
    MemberSignUpResponseDto signUp(
            MemberSignUpRequestDto requestDto, MultipartFile profileImage, HttpServletRequest request);

    MemberSignUpResponseDto adminSignUp(MemberSignUpRequestDto requestDto, MultipartFile profileImage);
    EmailCheckResponseDto checkEmail(String email);
    MemberInfoResponseDto getMemberInfoById(Long memberId);
    MemberInfoResponseDto completeMemberProfile(Long memberId, MemberOnboardingRequestDto requestDto);
    MemberInfoResponseDto completeSocialSignup(
            String pendingToken, MemberOnboardingRequestDto requestDto, HttpServletRequest request);
    MemberInfoResponseDto updateUserInfo(Long memberId, MemberUpdateRequestDto requestDto);

    MemberInfoResponseDto changePassword(Long memberId, MemberChangePasswordRequestDto requestDto);

    MemberInfoResponseDto updateProfileImage(Long memberId, MultipartFile profileImage);
    TempPasswordResponseDto sendTempPassword(TempPasswordRequestDto requestDto, HttpServletRequest request);
    EmailVerificationResponseDto sendEmailVerificationCode(
            EmailVerificationRequestDto requestDto, HttpServletRequest request);
    EmailVerificationResponseDto verifyEmailCode(EmailVerificationDto requestDto, HttpServletRequest request);
    boolean isAdmin(Long memberId);

    void withdraw(Long memberId, MemberWithdrawRequestDto requestDto);
}
