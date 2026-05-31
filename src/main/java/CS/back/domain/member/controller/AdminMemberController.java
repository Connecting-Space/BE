package CS.back.domain.member.controller;

import CS.back.domain.member.dto.AdminMemberPageResponseDto;
import CS.back.domain.member.service.AdminMemberService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/members")
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    @GetMapping
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<AdminMemberPageResponseDto>> listMembers(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        AdminMemberPageResponseDto response = adminMemberService.listMembers(name, email, page, size);
        return ApiResponse.toResponseEntity(SuccessCode.OK, response);
    }
}
