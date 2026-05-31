package CS.back.domain.event.service;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.event.dto.EventResponseDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.multipart.MultipartFile;

public interface EventService {
    CompletableFuture<EventResponseDto> createEvent(Long memberId, String eventData, List<MultipartFile> titleImageFiles)
            throws JsonProcessingException;
    CompletableFuture<EventResponseDto> updateEvent(Long memberId, Long eventId, String eventData, List<MultipartFile> titleImageFiles)
            throws JsonProcessingException;
    void deleteEvent(Long memberId, Long eventId);
    List<EventResponseDto> getAllEvents();
    List<EventResponseDto> getInactiveEventsForAdmin();
    EventResponseDto setEventPublic(Long eventId, boolean isPublic);
    EventResponseDto getEvent(Long eventId);
    EventResponseDto getEvent(Long eventId, Long requesterMemberId);
    List<EventResponseDto> getEventsByMemberId(Long memberId);
    List<BoothPublicListItemDto> getBoothsByEventId(Long eventId);

    /** 연결 부스 id 집합 크기 — 목록 카드 표시용 */
    int countLinkedBoothsForEvent(Long eventId);
}
