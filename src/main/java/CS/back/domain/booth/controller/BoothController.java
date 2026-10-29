package CS.back.domain.booth.controller;

import static org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import CS.back.domain.booth.service.BoothService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/booths")
@RequiredArgsConstructor
public class BoothController {

    private final BoothService boothService;
    private final AnalyticsLogService analyticsLogService;

    // 누구나 부스 생성 가능 (이벤트 연결은 별도 API로 처리)
    @PostMapping(value = "/create", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoothResponseDto>> createBooth(
            @AuthenticationPrincipal Long memberId,
            @RequestPart("boothData") String boothData,
            @RequestPart(value = "titleImage", required = false) MultipartFile[] titleImageFiles)
            throws JsonProcessingException {
        List<MultipartFile> files = titleImageFiles == null ? List.of() : Arrays.stream(titleImageFiles).filter(f -> f != null && !f.isEmpty()).collect(Collectors.toList());
        BoothResponseDto booth = boothService.createBooth(memberId, boothData, files).join();
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, booth);
    }

    @PostMapping(value = "/events/{eventId}/precreate", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoothResponseDto>> createBoothForEventTemplate(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestPart("boothData") String boothData,
            @RequestPart(value = "titleImage", required = false) MultipartFile[] titleImageFiles)
            throws JsonProcessingException {
        List<MultipartFile> files =
                titleImageFiles == null
                        ? List.of()
                        : Arrays.stream(titleImageFiles).filter(f -> f != null && !f.isEmpty()).collect(Collectors.toList());
        BoothResponseDto booth = boothService.createBoothForEventTemplate(memberId, eventId, boothData, files).join();
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, booth);
    }

    @PostMapping(value = "/update/{boothId}", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoothResponseDto>> updateBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @RequestPart("boothData") String boothData,
            @RequestPart(value = "titleImage", required = false) MultipartFile[] titleImageFiles,
            HttpServletRequest request)
            throws JsonProcessingException {
        List<MultipartFile> files = titleImageFiles == null ? List.of() : Arrays.stream(titleImageFiles).filter(f -> f != null && !f.isEmpty()).collect(Collectors.toList());
        BoothResponseDto updated = boothService.updateBooth(memberId, boothId, boothData, files).join();
        Long eventId = boothService.findFirstLinkedEventId(boothId).orElse(null);
        analyticsLogService.trackMemberAction(
                memberId, AnalyticsActionType.BOOTH_UPDATE, eventId, boothId, null, request);
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    @DeleteMapping("/delete/{boothId}")
    public ResponseEntity<ApiResponse<Void>> deleteBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            HttpServletRequest request) {
        Long eventId = boothService.findFirstLinkedEventId(boothId).orElse(null);
        boothService.deleteBooth(memberId, boothId);
        analyticsLogService.trackMemberAction(
                memberId, AnalyticsActionType.BOOTH_DELETE, eventId, boothId, null, request);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @PreAuthorize("@auth.isAuthenticatedSelf(#memberId)")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<BoothResponseDto>>> getMyBooths(
            @AuthenticationPrincipal Long memberId) {
        List<BoothResponseDto> booths = boothService.getByMemberId(memberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, booths);
    }


    @GetMapping("/{eventId}/all")
    public ResponseEntity<ApiResponse<List<BoothResponseDto>>> getByEventId(@PathVariable Long eventId) {
        List<BoothResponseDto> events = boothService.getByEventId(eventId).orElse(List.of());
        return ApiResponse.toResponseEntity(SuccessCode.OK, events);
    }

    @GetMapping("/{boothId}")
    public ResponseEntity<ApiResponse<BoothResponseDto>> getBoothById(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @RequestParam(value = "source", required = false) String source,
            @RequestParam(value = "includeSessionViews", defaultValue = "false") boolean includeSessionViews,
            HttpServletRequest request) {
        BoothResponseDto booth = boothService.getBooth(memberId, boothId, includeSessionViews);
        return ApiResponse.toResponseEntity(SuccessCode.OK, booth);
    }

    //특정 부스를 이벤트에 연결 (link)
    @PostMapping("/link/{boothId}/event/{eventId}")
    public ResponseEntity<ApiResponse<BoothResponseDto>> linkBoothToEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @PathVariable Long eventId) {
        BoothResponseDto dto = boothService.linkBoothToEvent(memberId, boothId, eventId).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, dto);
    }

    //특정 부스를 이벤트에서 연결 해제 (unlink)
    @DeleteMapping("/unlink/{boothId}/event/{eventId}")
    public ResponseEntity<ApiResponse<Void>> unlinkBoothFromEvent(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @PathVariable Long eventId) {
        boothService.unlinkBoothFromEvent(memberId, boothId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @PostMapping(value = "/inline-image/upload", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<String>> uploadInlineImage(
            @AuthenticationPrincipal Long memberId,
            @RequestPart("file") MultipartFile file) {
        String url = boothService.uploadInlineImage(memberId, file);
        return ApiResponse.toResponseEntity(SuccessCode.OK, url);
    }

    @GetMapping("/{boothId}/co-owners")
    public ResponseEntity<ApiResponse<List<BoothOwnerMemberDto>>> listCoOwners(
            @AuthenticationPrincipal Long memberId, @PathVariable Long boothId) {
        return ApiResponse.toResponseEntity(SuccessCode.OK, boothService.listCoOwners(memberId, boothId));
    }

    @PostMapping("/{boothId}/co-owners/{targetMemberId}")
    public ResponseEntity<ApiResponse<Void>> addCoOwner(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @PathVariable Long targetMemberId) {
        boothService.addCoOwner(memberId, boothId, targetMemberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }

    @DeleteMapping("/{boothId}/co-owners/{targetMemberId}")
    public ResponseEntity<ApiResponse<Void>> removeCoOwner(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @PathVariable Long targetMemberId) {
        boothService.removeCoOwner(memberId, boothId, targetMemberId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, null);
    }
}
