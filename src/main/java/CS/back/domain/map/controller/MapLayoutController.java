package CS.back.domain.map.controller;

import CS.back.domain.map.dto.MapLayoutDto;
import CS.back.domain.map.service.MapLayoutService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/maps")
@RequiredArgsConstructor
public class MapLayoutController {

    private final MapLayoutService mapLayoutService;

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping("/{eventId}")
    public ResponseEntity<ApiResponse<MapLayoutDto>> createOrUpdate(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestBody String mapJson) {
        MapLayoutDto dto = mapLayoutService.createOrUpdate(memberId, eventId, mapJson);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, dto);
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<MapLayoutDto>> getByEventId(@PathVariable Long eventId) {
        MapLayoutDto dto = mapLayoutService.getByEventId(eventId).orElse(null);
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @DeleteMapping("/{eventId}")
    public ResponseEntity<ApiResponse<Void>> deleteByEventId(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId) {
        mapLayoutService.deleteByEventId(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @PreAuthorize("@auth.isAdmin(#memberId) or @eventRoleAuth.hasOrganizerRole(#memberId, #eventId)")
    @PostMapping(value = "/{eventId}/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<MapLayoutUploadResponse>> uploadLayoutImage(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestPart("file") MultipartFile file) {
        String url = mapLayoutService.uploadLayoutImage(memberId, eventId, file);
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, new MapLayoutUploadResponse(url));
    }

    public record MapLayoutUploadResponse(String url) {}
}
