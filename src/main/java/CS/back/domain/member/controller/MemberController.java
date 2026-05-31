package CS.back.domain.member.controller;

import CS.back.domain.member.dto.EmailCheckResponseDto;
import CS.back.domain.member.dto.EmailVerificationDto;
import CS.back.domain.member.dto.EmailVerificationRequestDto;
import CS.back.domain.member.dto.EmailVerificationResponseDto;
import CS.back.domain.member.dto.MemberChangePasswordRequestDto;
import CS.back.domain.member.dto.MemberInfoResponseDto;
import CS.back.domain.member.dto.MemberOnboardingRequestDto;
import CS.back.domain.member.dto.MemberSignUpRequestDto;
import CS.back.domain.member.dto.MemberSignUpResponseDto;
import CS.back.domain.member.dto.MemberWithdrawRequestDto;
import CS.back.domain.member.dto.MemberUpdateRequestDto;
import CS.back.domain.member.dto.TempPasswordRequestDto;
import CS.back.domain.member.dto.TempPasswordResponseDto;
import CS.back.domain.member.service.MemberService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.ErrorCode;
import CS.back.global.response.SuccessCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {


    private final MemberService memberService;

    /**
     * multipart: part {@code data} = application/json({@link MemberSignUpRequestDto}),
     * 선택 part {@code profileImage} = 이미지 파일.
     */
    @PostMapping(value = "/signup", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MemberSignUpResponseDto>> signUp(
            @RequestPart("data") @Valid MemberSignUpRequestDto requestDto,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage,
            HttpServletRequest request) {
        MemberSignUpResponseDto responseDto = memberService.signUp(requestDto, profileImage, request);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, responseDto);
    }

    @GetMapping("/check-email")
    public ApiResponse<EmailCheckResponseDto> checkEmail(@RequestParam String email) {

        // 이메일 검증
        if (email == null || email.trim().isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이메일을 입력해주세요.");
        }
        EmailCheckResponseDto response = memberService.checkEmail(email);
        return ApiResponse.onSuccessWithMessage(response, "사용가능한 이메일입니다.");
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> getMyInfo(@AuthenticationPrincipal Long memberId) {

        // 사용자 ID 검증
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberInfoResponseDto memberInfo = memberService.getMemberInfoById(memberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, memberInfo);
    }

    /**
     * 소셜 최초 가입 후 주소·성별·생년월일 등 프로필 완료 (비밀번호 불필요).
     */
    @PatchMapping("/me/onboarding")
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> completeOnboarding(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody MemberOnboardingRequestDto requestDto) {
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberInfoResponseDto updated = memberService.completeMemberProfile(memberId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    /**
     * 프로필 사진만 변경 (multipart {@code profileImage}).
     */
    @PatchMapping(value = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> updateProfileImage(
            @AuthenticationPrincipal Long memberId,
            @RequestPart("profileImage") MultipartFile profileImage) {
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberInfoResponseDto updated = memberService.updateProfileImage(memberId, profileImage);
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> updateMyInfo(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody MemberUpdateRequestDto requestDto) {
        // 사용자 ID 검증
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberInfoResponseDto updatedUserInfo = memberService.updateUserInfo(memberId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, updatedUserInfo);
    }

    @PatchMapping("/me/password")
    public ResponseEntity<ApiResponse<MemberInfoResponseDto>> changeMyPassword(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody MemberChangePasswordRequestDto requestDto) {
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberInfoResponseDto updated = memberService.changePassword(memberId, requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    /**
     * 회원 탈퇴 (일반: 비밀번호 필요, 소셜: 비밀번호 생략). 관리자 계정은 불가.
     */
    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(
            @AuthenticationPrincipal Long memberId,
            @RequestBody(required = false) MemberWithdrawRequestDto requestDto) {
        if (memberId == null || memberId <= 0) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "유효하지 않은 사용자 정보입니다.");
        }
        MemberWithdrawRequestDto body = requestDto != null ? requestDto : new MemberWithdrawRequestDto();
        memberService.withdraw(memberId, body);
        return SuccessCode.RESOURCE_DELETED.toResponseEntity();
    }

    @PostMapping("/temp-password")
    public ResponseEntity<ApiResponse<TempPasswordResponseDto>> sendTempPassword(
            @Valid @RequestBody TempPasswordRequestDto requestDto,
            HttpServletRequest request) {
        TempPasswordResponseDto response = memberService.sendTempPassword(requestDto, request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @PostMapping("/email-verification/send")
    public ResponseEntity<ApiResponse<EmailVerificationResponseDto>> sendEmailVerificationCode(
            @Valid @RequestBody EmailVerificationRequestDto requestDto,
            HttpServletRequest request) {
        EmailVerificationResponseDto response = memberService.sendEmailVerificationCode(requestDto, request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @PostMapping("/email-verification/verify")
    public ResponseEntity<ApiResponse<EmailVerificationResponseDto>> verifyEmailCode(
            @Valid @RequestBody EmailVerificationDto requestDto,
            HttpServletRequest request) {
        EmailVerificationResponseDto response = memberService.verifyEmailCode(requestDto, request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
