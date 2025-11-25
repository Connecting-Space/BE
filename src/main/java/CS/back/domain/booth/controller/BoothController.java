package CS.back.domain.booth.controller;


import static org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.service.BoothService;
import CS.back.global.response.ApiResponse;
import CS.back.global.response.SuccessCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/booths")
@RequiredArgsConstructor
public class BoothController {

    private final BoothService boothService;

    @PreAuthorize("@auth.isAdmin(#memberId)")
    @PostMapping(value = "/create/{eventId}", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoothResponseDto>> createBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long eventId,
            @RequestPart("boothData") String boothData,
            @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile)
            throws JsonProcessingException {
        BoothResponseDto booth = boothService.createBooth(memberId, eventId, boothData, titleImageFile).join();
        return ApiResponse.toResponseEntity(SuccessCode.CREATED, booth);
    }

    @PreAuthorize("@auth.isAdmin(#memberId)")
    @PostMapping(value = "/update/{boothId}", consumes = MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<BoothResponseDto>> updateBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId,
            @RequestPart("boothData") String boothData,
            @RequestPart(value = "titleImage", required = false) MultipartFile titleImageFile)
            throws JsonProcessingException {
        BoothResponseDto updated = boothService.updateBooth(memberId, boothId, boothData, titleImageFile).join();
        return ApiResponse.toResponseEntity(SuccessCode.OK, updated);
    }

    @PreAuthorize("@auth.isAdmin(#memberId)")
    @DeleteMapping("/delete/{boothId}")
    public ResponseEntity<ApiResponse<Void>> deleteBooth(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long boothId) {
        boothService.deleteBooth(memberId, boothId);
        return ApiResponse.toResponseEntity(SuccessCode.RESOURCE_DELETED, null);
    }

    @GetMapping("/{eventId}/all")
    public ResponseEntity<ApiResponse<Optional<List<BoothResponseDto>>>> getByEventId(@AuthenticationPrincipal Long memberId,
                                                                                    @PathVariable Long eventId) {
        Optional<List<BoothResponseDto>> events = boothService.getByEventId(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, events);
    }

    @GetMapping("/{boothId}")
    public ResponseEntity<ApiResponse<Optional<BoothResponseDto>>> getEventById(@AuthenticationPrincipal Long memberId,
                                                                                @PathVariable Long eventId) {
        Optional<BoothResponseDto> event = boothService.getBooth(memberId, eventId);
        return ApiResponse.toResponseEntity(SuccessCode.OK, event);
    }

}
