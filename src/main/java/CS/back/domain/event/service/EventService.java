package CS.back.domain.event.service;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.event.dto.EventResponseDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface EventService {
    CompletableFuture<EventResponseDto> createEvent(Long memberId, String eventData, MultipartFile titleImageFile)
            throws JsonProcessingException;
    CompletableFuture<EventResponseDto> updateEvent(Long memberId, Long eventId, String eventData, MultipartFile titleImageFile)
            throws JsonProcessingException;
    void deleteEvent(Long memberId, Long eventId);
    Optional<List<EventResponseDto>> getAllEvents();
    Optional<EventResponseDto> getEvent(Long memberId, Long eventId);
}
