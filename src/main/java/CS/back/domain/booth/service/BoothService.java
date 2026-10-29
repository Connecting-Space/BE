package CS.back.domain.booth.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface BoothService {

    CompletableFuture<BoothResponseDto> createBooth(Long memberId, String boothData, List<MultipartFile> titleImageFiles)
            throws JsonProcessingException;
    CompletableFuture<BoothResponseDto> createBoothForEventTemplate(
            Long memberId, Long eventId, String boothData, List<MultipartFile> titleImageFiles) throws JsonProcessingException;
    CompletableFuture<BoothResponseDto> updateBooth(Long memberId, Long boothId, String eventData, List<MultipartFile> titleImageFiles)
            throws JsonProcessingException;
    void deleteBooth(Long memberId, Long boothId);
    List<BoothResponseDto> getByMemberId(Long memberId);
    CompletableFuture<BoothResponseDto> linkBoothToEvent(Long memberId, Long boothId, Long eventId);
    void unlinkBoothFromEvent(Long memberId, Long boothId, Long eventId);

    Optional<List<BoothResponseDto>> getByEventId(Long eventId);
    BoothResponseDto getBooth(Long memberId, Long boothId);
    BoothResponseDto getBooth(Long memberId, Long boothId, boolean includeSessionViews);
    boolean isBoothOwner(Long memberId, Long boothId);

    /** Linked event id for analytics when the request has no event id (e.g. booth-only track). */
    Optional<Long> findFirstLinkedEventId(Long boothId);

    String uploadInlineImage(Long memberId, MultipartFile file);

    List<BoothOwnerMemberDto> listCoOwners(Long memberId, Long boothId);

    void addCoOwner(Long requesterMemberId, Long boothId, Long targetMemberId);

    void removeCoOwner(Long requesterMemberId, Long boothId, Long targetMemberId);
}
