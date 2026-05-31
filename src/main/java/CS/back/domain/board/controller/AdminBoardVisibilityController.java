package CS.back.domain.board.controller;

import CS.back.domain.board.dto.BoardResponseDto;
import CS.back.domain.board.service.BoardService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/boards")
@RequiredArgsConstructor
public class AdminBoardVisibilityController {

    private final BoardService boardService;

    @PatchMapping("/{boardId}/visibility")
    @PreAuthorize("@auth.isAdmin(#memberId)")
    public ResponseEntity<ApiResponse<BoardResponseDto>> updateVisibility(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boardId,
            @Valid @RequestBody BoardVisibilityUpdateRequest request) {
        BoardResponseDto dto = boardService.setBoardPublic(boardId, request.getIsPublic());
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @Getter
    @Setter
    public static class BoardVisibilityUpdateRequest {
        @NotNull
        private Boolean isPublic;
    }
}
