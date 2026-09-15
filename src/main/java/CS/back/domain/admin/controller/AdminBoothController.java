package CS.back.domain.admin.controller;

import CS.back.domain.admin.dto.AdminBoothCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualCommentRequest;
import CS.back.domain.admin.dto.ManualLikeRequest;
import CS.back.domain.admin.service.AdminBoothService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/booths")
@RequiredArgsConstructor
public class AdminBoothController {

    private final AdminBoothService adminBoothService;

    @PatchMapping("/{boothId}/counts")
    public ResponseEntity<Void> updateCounts(@PathVariable Long boothId, @RequestBody AdminBoothCountsUpdateRequest req) {
        adminBoothService.updateBoothCounts(boothId, req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{boothId}/likes/manual")
    public ResponseEntity<Void> createManualLike(@PathVariable Long boothId, @RequestBody ManualLikeRequest req) {
        adminBoothService.createManualBoothLike(boothId, req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{boothId}/comments/manual")
    public ResponseEntity<Void> createManualComment(@PathVariable Long boothId, @RequestBody ManualCommentRequest req) {
        adminBoothService.createManualBoothComment(boothId, req);
        return ResponseEntity.ok().build();
    }
}
