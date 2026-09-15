package CS.back.domain.admin.controller;

import CS.back.domain.admin.dto.AdminBoothCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualCommentRequest;
import CS.back.domain.admin.dto.ManualLikeRequest;
import CS.back.domain.admin.service.AdminBoothService;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/booths")
@RequiredArgsConstructor
public class AdminBoothController {

    private final AdminBoothService adminBoothService;

    @PatchMapping("/{boothId}/counts")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> updateCounts(@AuthenticationPrincipal Long memberId, @PathVariable Long boothId, @RequestBody AdminBoothCountsUpdateRequest req) {
        adminBoothService.updateBoothCounts(boothId, req);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<List<BoothPublicListItemDto>>> listBooths(@AuthenticationPrincipal Long memberId) {
        List<BoothPublicListItemDto> items = adminBoothService.listBooths();
        return ApiResponse.toResponseEntity(SuccessCode.OK, items);
    }

    @PostMapping("/{boothId}/likes/manual")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> createManualLike(@AuthenticationPrincipal Long memberId, @PathVariable Long boothId, @RequestBody ManualLikeRequest req) {
        adminBoothService.createManualBoothLike(boothId, req, memberId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{boothId}/comments/manual")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<Void> createManualComment(@AuthenticationPrincipal Long memberId, @PathVariable Long boothId, @RequestBody ManualCommentRequest req) {
        adminBoothService.createManualBoothComment(boothId, req, memberId);
        return ResponseEntity.ok().build();
    }
}
