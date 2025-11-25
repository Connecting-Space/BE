package CS.back.domain.booth.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.event.dto.EventResponseDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface BoothService {

    CompletableFuture<BoothResponseDto> createBooth(Long memberId, Long eventId, String eventData, MultipartFile titleImageFile)
            throws JsonProcessingException;
    CompletableFuture<BoothResponseDto> updateBooth(Long memberId, Long boothId, String eventData, MultipartFile titleImageFile)
            throws JsonProcessingException;
    void deleteBooth(Long memberId, Long eventId);
    Optional<List<BoothResponseDto>> getByEventId(Long memberId, Long eventId);
    Optional<BoothResponseDto> getBooth(Long memberId, Long eventId);
}
