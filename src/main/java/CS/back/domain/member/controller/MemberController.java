package CS.back.domain.member.controller;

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
import CS.back.domain.member.service.MemberService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.ErrorCode;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {


    private final MemberService memberService;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<MemberSignUpResponseDto>> signUp(@Valid @RequestBody MemberSignUpRequestDto requestDto) {
        MemberSignUpResponseDto responseDto = memberService.signUp(requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, responseDto);
    }

    @PostMapping("/admin/signup")
    public ResponseEntity<ApiResponse<MemberSignUpResponseDto>> adminSignUp(@Valid @RequestBody MemberSignUpRequestDto requestDto) {
        MemberSignUpResponseDto responseDto = memberService.adminSignUp(requestDto);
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

    @PostMapping("/temp-password")
    public ResponseEntity<ApiResponse<TempPasswordResponseDto>> sendTempPassword(
            @Valid @RequestBody TempPasswordRequestDto requestDto) {
        TempPasswordResponseDto response = memberService.sendTempPassword(requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @PostMapping("/email-verification/send")
    public ResponseEntity<ApiResponse<EmailVerificationResponseDto>> sendEmailVerificationCode(
            @Valid @RequestBody EmailVerificationRequestDto requestDto) {
        EmailVerificationResponseDto response = memberService.sendEmailVerificationCode(requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }

    @PostMapping("/email-verification/verify")
    public ResponseEntity<ApiResponse<EmailVerificationResponseDto>> verifyEmailCode(
            @Valid @RequestBody EmailVerificationDto requestDto) {
        EmailVerificationResponseDto response = memberService.verifyEmailCode(requestDto);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
