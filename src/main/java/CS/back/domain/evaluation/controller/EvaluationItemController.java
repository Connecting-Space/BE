package CS.back.domain.evaluation.controller;

import CS.back.domain.evaluation.dto.EvaluationItemCreateRequestDto;
import CS.back.domain.evaluation.dto.EvaluationItemResponseDto;
import CS.back.domain.evaluation.dto.EvaluationItemUpdateRequestDto;
import CS.back.domain.evaluation.service.EvaluationItemService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/events/{eventId}/evaluation-templates/{templateId}/items")
public class EvaluationItemController {

    private final EvaluationItemService evaluationItemService;

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping
    public ResponseEntity<ApiResponse<EvaluationItemResponseDto>> createItem(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long templateId,
            @RequestBody @Valid EvaluationItemCreateRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, evaluationItemService.createItem(memberId, eventId, templateId, requestDto));
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping("/{itemId}")
    public ResponseEntity<ApiResponse<EvaluationItemResponseDto>> updateItem(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long templateId,
            @PathVariable Long itemId,
            @RequestBody @Valid EvaluationItemUpdateRequestDto requestDto) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationItemService.updateItem(memberId, eventId, templateId, itemId, requestDto));
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping("/{itemId}/delete")
    public ResponseEntity<ApiResponse<Void>> deleteItem(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @PathVariable Long templateId,
            @PathVariable Long itemId) {
        evaluationItemService.deleteItem(memberId, eventId, templateId, itemId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<EvaluationItemResponseDto>>> getItems(
            @PathVariable Long eventId,
            @PathVariable Long templateId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, evaluationItemService.getItems(eventId, templateId));
    }
}
