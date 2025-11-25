package CS.back.domain.event.service;


import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.event.dto.CreateRequestDto;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.dto.UpdateRequestDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final S3UploadUtil s3UploadUtil;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;


    @Override
    @Transactional
    public CompletableFuture<EventResponseDto> createEvent(Long memberId, String eventData, MultipartFile eventImage)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        CreateRequestDto requestDto = objectMapper.readValue(eventData, CreateRequestDto.class);

        // 프로필 이미지 업로드 (비동기 처리)
        String pathPrefix = "event_images/" + requestDto.getTitle();
        String defaultImageUrl = "";
        String imageUrl = s3UploadUtil.uploadAsync(eventImage, pathPrefix, defaultImageUrl).join();
        Event event = EventMapper.toEntity(requestDto, imageUrl);
        eventRepository.save(event);
        return CompletableFuture.completedFuture(EventMapper.toResponseDto(event));
    }

    @Override
    @Transactional
    public CompletableFuture<EventResponseDto> updateEvent(Long memberId, Long eventId, String eventData, MultipartFile eventImage)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        UpdateRequestDto requestDto = objectMapper.readValue(eventData, UpdateRequestDto.class);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

//        if (event.getEventRoles().stream()
//                .noneMatch(r -> r.getMember() != null
//                        && java.util.Objects.equals(r.getMember().getId(), memberId)
//                        && "ORGANIZER".equalsIgnoreCase(String.valueOf(r.getRole())))) {
//            throw new ApiException(ErrorCode.FORBIDDEN, "Member does not have permission to update this event.");
//        }

        if (requestDto.getTitle() != null) event.setTitle(requestDto.getTitle());
        if (requestDto.getDescription() != null) event.setDescription(requestDto.getDescription());
        if (requestDto.getStartDate() != null) event.setStartDate(requestDto.getStartDate());
        if (requestDto.getEndDate() != null) event.setEndDate(requestDto.getEndDate());
        if (requestDto.getLocation() != null) event.setLocation(requestDto.getLocation());

        if (eventImage != null && !eventImage.isEmpty()) {
            String pathPrefix = "event_images/" + (requestDto.getTitle() != null ? requestDto.getTitle() : event.getTitle());
            String oldUrl = event.getTitleImage();

            String uploadedUrl = s3UploadUtil.uploadSync(eventImage, pathPrefix, oldUrl);

            if (oldUrl != null && !oldUrl.isEmpty()) {
                s3AsyncService.deleteFile(oldUrl);
            }

            event.setTitleImage(uploadedUrl);

        } else {
            String oldUrl = event.getTitleImage();

            if (oldUrl != null && !oldUrl.isEmpty()) {
                s3AsyncService.deleteFile(oldUrl);
            }
            event.setTitleImage(null);
        }


        Event updated = eventRepository.save(event);
        return CompletableFuture.completedFuture(EventMapper.toResponseDto(updated));
    }

    @Override
    @Transactional
    public void deleteEvent(Long memberId, Long eventId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        eventRepository.delete(event);
    }

    @Override
    public Optional<List<EventResponseDto>> getAllEvents(){

        List<Event> events = eventRepository.findAll();
        List<EventResponseDto> eventDtos = events.stream()
                .map(EventMapper::toResponseDto)
                .toList();
        return Optional.of(eventDtos);
    }

    @Override
    public Optional<EventResponseDto> getEvent(Long memberId, Long eventId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        EventResponseDto eventDto = EventMapper.toResponseDto(event);
        return Optional.of(eventDto);
    }
}