package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.LinkDto;
import CS.back.domain.booth.repository.BoothLinkRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.dto.EventCreateRequestDto;
import CS.back.domain.event.dto.EventResponseDto;
import CS.back.domain.event.dto.EventUpdateRequestDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import CS.back.domain.event.entity.EventRoleType;
import java.time.LocalDateTime;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class EventServiceImpl implements EventService {
    private static final Pattern S3_URL_PATTERN =
            Pattern.compile("https://[^\\s\"'<>]+\\.amazonaws\\.com/[^\\s\"'<>]+");

    private final EventRepository eventRepository;
    private final EventRoleRepository eventRoleRepository;
    private final EventCascadeDeleteService eventCascadeDeleteService;
    private final MemberRepository memberRepository;
    private final BoothRepository boothRepository;
    private final BoothLinkRepository boothLinkRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final MapLayoutRepository mapLayoutRepository;
    private final ReactFlowMapLayoutPatcher mapLayoutPatcher;
    private final S3UploadUtil s3UploadUtil;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;
    private final DashboardService dashboardService;

    @Override
    @Transactional
    public CompletableFuture<EventResponseDto> createEvent(Long memberId, String eventData, List<MultipartFile> eventImages)
            throws JsonProcessingException {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        EventCreateRequestDto requestDto = objectMapper.readValue(eventData, EventCreateRequestDto.class);

        // 이미지 업로드 — 키에 제목(한글 등) 미포함, S3 PutObject 400 방지
        String pathPrefix = "event_images/m-" + memberId;
        String defaultImageUrl = "";
        List<String> uploadedUrls = s3UploadUtil.uploadAsync(eventImages, pathPrefix, defaultImageUrl).join();

        Event event = EventMapper.toEntity(requestDto, uploadedUrls.isEmpty() ? "" : uploadedUrls.get(0));
        event.setImageUrls(uploadedUrls);

        EventRole er = EventRole.of(member, event, EventRoleType.ORGANIZER);

        event.addEventRole(er);
        eventRepository.save(event);

        return CompletableFuture.completedFuture(toResponseDtoWithCooldownViews(event));
    }

    @Override
    @Transactional
    public CompletableFuture<EventResponseDto> updateEvent(Long memberId, Long eventId, String eventData,
            List<MultipartFile> eventImages)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        EventUpdateRequestDto requestDto = objectMapper.readValue(eventData, EventUpdateRequestDto.class);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        if (requestDto.getTitle() != null)
            event.setTitle(requestDto.getTitle());
        if (requestDto.getDescription() != null)
            event.setDescription(requestDto.getDescription());
        if (requestDto.getStartDate() != null)
            event.setStartDate(requestDto.getStartDate());
        if (requestDto.getEndDate() != null)
            event.setEndDate(requestDto.getEndDate());
        if (requestDto.getLocation() != null)
            event.setLocation(requestDto.getLocation());
        if (requestDto.getCategories() != null) {
            event.setBoothCategories(EventMapper.normalizeCategoryDefinitions(requestDto.getCategories()));
        }
        if (requestDto.getInviteOnly() != null) {
            event.setInviteOnly(requestDto.getInviteOnly());
        }
        event.setStatus(EventMapper.resolveStatusBySchedule(event.getStartDate(), event.getEndDate(), LocalDateTime.now()));

        if (eventImages != null && !eventImages.isEmpty()) {
            String pathPrefix = "event_images/e-" + eventId;
            List<String> oldUrls = event.getImageUrls();

            List<String> uploadedUrls = s3UploadUtil.uploadSync(eventImages, pathPrefix, "");

            if (oldUrls != null) {
                for (String oldUrl : oldUrls) {
                    if (oldUrl != null && !oldUrl.isEmpty()) s3AsyncService.deleteFile(oldUrl);
                }
            }

            event.setTitleImage(uploadedUrls.isEmpty() ? null : uploadedUrls.get(0));
            event.setImageUrls(uploadedUrls);
        }

        Event updated = eventRepository.save(event);
        return CompletableFuture.completedFuture(toResponseDtoWithCooldownViews(updated));
    }

    @Override
    @Transactional
    public void deleteEvent(Long memberId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));
        final Set<String> eventMediaUrls = new LinkedHashSet<>();
        if (event.getTitleImage() != null && !event.getTitleImage().isBlank()) {
            eventMediaUrls.add(event.getTitleImage().trim());
        }
        if (event.getImageUrls() != null) {
            for (String u : event.getImageUrls()) {
                if (u != null && !u.isBlank()) eventMediaUrls.add(u.trim());
            }
        }
        eventMediaUrls.addAll(extractS3Urls(event.getDescription()));

        eventCascadeDeleteService.deleteAllDependentRows(eventId);

        event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));
        eventRepository.delete(event);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            for (String url : eventMediaUrls) {
                                s3AsyncService.deleteFile(url);
                            }
                        }
                    });
        } else {
            log.warn("deleteEvent: 트랜잭션 동기화 없음 — 이벤트 S3 정리를 즉시 실행합니다 eventId={}", eventId);
            for (String url : eventMediaUrls) {
                s3AsyncService.deleteFile(url);
            }
        }
    }

    @Override
    public List<EventResponseDto> getAllEvents() {

        List<Event> events = eventRepository.findAllWithRoles();
        return events.stream()
                .map(this::toResponseDtoWithCooldownViews)
                .toList();
    }

    @Override
    public List<EventResponseDto> getInactiveEventsForAdmin() {
        List<Event> events = eventRepository.findAllInactiveWithRoles();
        return events.stream().map(this::toResponseDtoWithCooldownViews).toList();
    }

    @Override
    @Transactional
    public EventResponseDto setEventPublic(Long eventId, boolean isPublic) {
        Event event = eventRepository.findByIdWithRoles(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));
        event.setIsPublic(isPublic);
        Event saved = eventRepository.save(event);
        return toResponseDtoWithCooldownViews(saved);
    }

    @Override
    public EventResponseDto getEvent(Long eventId) {
        return getEvent(eventId, null);
    }

    @Override
    public EventResponseDto getEvent(Long eventId, Long requesterMemberId) {
        Event event = eventRepository.findByIdWithRoles(eventId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));
        if (Boolean.FALSE.equals(event.getIsPublic()) && !canAccessNonPublicEvent(requesterMemberId, eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId);
        }
        return toResponseDtoWithCooldownViews(event);
    }

    @Override
    public List<EventResponseDto> getEventsByMemberId(Long memberId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        List<Event> events = eventRepository.findAllWithRolesByMemberIdAndRoleIn(memberId,
                List.of("BOOTH_OWNER", "ORGANIZER", "STAFF")); // Role이 enum이면 타입에 맞게 조정

        return events.stream()
                .map(this::toResponseDtoWithCooldownViews)
                .toList();
    }

    private EventResponseDto toResponseDtoWithCooldownViews(Event event) {
        EventResponseDto dto = EventMapper.toResponseDto(event);
        dto.setCooldownViewCount(dashboardService.countCooldownAppliedEventViews(event.getId()));
        dto.setTotalBooths(collectLinkedBoothIds(event).size());
        return dto;
    }

    private boolean canAccessNonPublicEvent(Long requesterMemberId, Long eventId) {
        if (requesterMemberId == null) {
            return false;
        }
        boolean isAdmin = memberRepository.findById(requesterMemberId)
                .map(member -> member.getRole() == Role.ADMIN)
                .orElse(false);
        if (isAdmin) {
            return true;
        }
        EventRoleId roleId = new EventRoleId(requesterMemberId, eventId);
        return eventRoleRepository.findById(roleId)
                .map(eventRole -> eventRole.getRole() == EventRoleType.ORGANIZER)
                .orElse(false);
    }

    @Override
    public int countLinkedBoothsForEvent(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));
        return collectLinkedBoothIds(event).size();
    }

    @Override
    public List<BoothResponseDto> getBoothsByEventId(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        Set<Long> boothIdSet = collectLinkedBoothIds(event);

        if (boothIdSet.isEmpty()) {
            return List.of();
        }

        List<Long> boothIds = new ArrayList<>(boothIdSet);
        List<BoothResponseDto> dtos = boothRepository.findBoothDtosByBoothIds(boothIds);
        return enrichBoothDtos(dtos);
    }

    private Set<Long> collectLinkedBoothIds(Event event) {
        Set<Long> boothIdSet = new LinkedHashSet<>();

        boothRepository.findBoothDtosByEventId(event.getId()).stream()
                .map(BoothResponseDto::getId)
                .filter(id -> id != null)
                .forEach(boothIdSet::add);

        boothSlotAssignmentRepository.findLinkedBoothIdsByEvent_Id(event.getId()).stream()
                .filter(id -> id != null)
                .forEach(boothIdSet::add);

        resolveMapJson(event).ifPresent(mapJson -> boothIdSet.addAll(mapLayoutPatcher.collectPlacedBoothIdsFromMapJson(mapJson)));

        return boothIdSet;
    }

    private Optional<String> resolveMapJson(Event event) {
        return mapLayoutRepository.findByEventId(event.getId())
                .map(MapLayout::getMapJson)
                .filter(json -> json != null && !json.isBlank())
                .or(() -> Optional.ofNullable(event.getMapLayout()).filter(json -> !json.isBlank()));
    }

    private List<BoothResponseDto> enrichBoothDtos(List<BoothResponseDto> dtos) {
        if (dtos.isEmpty()) {
            return dtos;
        }

        List<Long> boothIds = dtos.stream()
                .map(BoothResponseDto::getId)
                .filter(id -> id != null)
                .toList();

        List<Object[]> imageRows = boothRepository.findImageUrlsByBoothIds(boothIds);

        Map<Long, List<String>> imageMap = new HashMap<>();
        for (Object[] row : imageRows) {
            Long boothId = (Long) row[0];
            String url = (String) row[1];
            imageMap.computeIfAbsent(boothId, k -> new ArrayList<>()).add(url);
        }

        List<Object[]> linkRows = boothLinkRepository.findLinksByBoothIds(boothIds);

        Map<Long, List<LinkDto>> linkMap = new HashMap<>();
        for (Object[] row : linkRows) {
            Long boothId = (Long) row[0];
            String label = (String) row[1];
            String url = (String) row[2];

            linkMap.computeIfAbsent(boothId, k -> new ArrayList<>())
                    .add(new LinkDto(label, url));
        }

        for (BoothResponseDto dto : dtos) {
            dto.setImageUrls(imageMap.getOrDefault(dto.getId(), List.of()));
            dto.setLinks(linkMap.getOrDefault(dto.getId(), List.of()));
            // 목록 API — cooldownViewCount(세션 집계)는 부스당 analytics 조회(N+1) 유발.
            // 공개 이벤트 부스 목록은 Booth.viewCount 사용. 세션 수는 GET /api/booths/{id}·대시보드에서 제공.
        }
        return dtos;
    }

    private List<String> extractS3Urls(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        Matcher matcher = S3_URL_PATTERN.matcher(raw);
        Set<String> urls = new LinkedHashSet<>();
        while (matcher.find()) {
            String hit = matcher.group();
            if (hit != null && !hit.isBlank()) {
                urls.add(hit.trim());
            }
        }
        return new ArrayList<>(urls);
    }

}

