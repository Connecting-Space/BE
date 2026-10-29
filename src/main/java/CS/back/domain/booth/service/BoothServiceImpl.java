package CS.back.domain.booth.service;

import CS.back.domain.board.service.BoardService;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import CS.back.domain.booth.dto.GalleryOrderItemDto;
import CS.back.domain.booth.dto.LinkDto;
import CS.back.domain.booth.dto.UpdateRequestDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.entity.BoothClaimStatus;
import CS.back.domain.booth.entity.BoothLink;
import CS.back.domain.booth.entity.BoothOwnerMember;
import CS.back.domain.booth.entity.BoothOwnerRoleType;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.consent.entity.ContentConsentActionType;
import CS.back.domain.consent.service.ContentConsentHistoryService;
import CS.back.domain.booth.dto.CreateRequestDto;
import CS.back.domain.comment.repository.CommentRepository;
import CS.back.domain.evaluation.entity.Evaluation;
import CS.back.domain.evaluation.entity.EvaluationAssignment;
import CS.back.domain.evaluation.entity.EvaluationTargetType;
import CS.back.domain.evaluation.repository.EvaluationAssignmentRepository;
import CS.back.domain.evaluation.repository.EvaluationRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventBoothSlotAssignment;
import CS.back.domain.event.dto.EventSummaryDto;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.service.EventRoleService;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class BoothServiceImpl implements BoothService {

    private static final int MAX_BOOTH_GALLERY_IMAGES = 20;
    private static final int MAX_LINK_LABEL_LENGTH = 80;
    private static final int MAX_LINK_URL_LENGTH = 2048;
    private static final Pattern S3_URL_PATTERN =
            Pattern.compile("https://[^\\s\"'<>]+\\.amazonaws\\.com/[^\\s\"'<>]+");

    private final BoothRepository boothRepository;
    private final BoothOwnerMemberRepository boothOwnerMemberRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final EventRoleService eventRoleService;
    private final BoardService boardService;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationAssignmentRepository evaluationAssignmentRepository;
    private final CommentRepository commentRepository;
    private final BoothLikeRepository boothLikeRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final MapLayoutRepository mapLayoutRepository;
    private final ReactFlowMapLayoutPatcher mapLayoutPatcher;
    private final S3UploadUtil s3UploadUtil;
    private final ObjectMapper objectMapper;
    private final S3AsyncService s3AsyncService;
    private final ContentConsentHistoryService contentConsentHistoryService;
    private final BoothCooldownViewSyncService boothCooldownViewSyncService;

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private BoothResponseDto attachCooldownViewCount(BoothResponseDto dto) {
        return dto;
    }

    private void applyPublicPrivacy(BoothResponseDto dto, boolean managedByRequester) {
        if (dto == null || managedByRequester) {
            return;
        }
        dto.setOwnerId(null);
        dto.setOwnerName(null);
        dto.setOwnerProfileImageUrl(null);
        dto.setViewCount(null);
        dto.setVisitorsCount(null);
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> createBooth(Long memberId, String boothData, List<MultipartFile> boothImages)
            throws JsonProcessingException {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId));

        CreateRequestDto requestDto = objectMapper.readValue(boothData, CreateRequestDto.class);
        validateContentConsent(requestDto.getContentPolicyAgreed(), requestDto.getConsentVersion());
        requestDto.setLinks(normalizeLinksForPersistence(requestDto.getLinks()));
        validateBoothGalleryImageCount(boothImages);

        // 누구나 부스 생성 가능 (이벤트 연결은 별도 API에서 처리)
        String pathPrefix = "booth_images/m-" + memberId;
        String defaultImageUrl = "";
        List<String> uploadedUrls = s3UploadUtil.uploadAsync(boothImages, pathPrefix, defaultImageUrl).join();
        Booth booth = BoothMapper.toEntity(member, requestDto, uploadedUrls.isEmpty() ? "" : uploadedUrls.get(0));
        booth.setClaimStatus(BoothClaimStatus.CLAIMED);
        booth.setImageUrls(uploadedUrls);
        boothRepository.save(booth);
        contentConsentHistoryService.record(
                member,
                ContentConsentActionType.BOOTH_CREATE,
                requestDto.getConsentVersion().trim(),
                null,
                booth.getId(),
                null);
        return CompletableFuture.completedFuture(attachCooldownViewCount(BoothMapper.toResponseDto(booth)));
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> createBoothForEventTemplate(
            Long memberId, Long eventId, String boothData, List<MultipartFile> boothImages) throws JsonProcessingException {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId));
        boolean isAdmin = member.getRole() != null && member.getRole().name().equals("ADMIN");
        if (!isAdmin && !eventRoleService.hasOrganizerRole(memberId, eventId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "주최자만 이벤트 사전 부스를 생성할 수 있습니다.");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        CreateRequestDto requestDto = objectMapper.readValue(boothData, CreateRequestDto.class);
        validateContentConsent(requestDto.getContentPolicyAgreed(), requestDto.getConsentVersion());
        requestDto.setLinks(normalizeLinksForPersistence(requestDto.getLinks()));
        validateBoothGalleryImageCount(boothImages);

        String pathPrefix = "booth_images/m-" + memberId;
        List<String> uploadedUrls = s3UploadUtil.uploadAsync(boothImages, pathPrefix, "").join();
        Booth booth = BoothMapper.toEntity(member, requestDto, uploadedUrls.isEmpty() ? "" : uploadedUrls.get(0));
        booth.setClaimStatus(BoothClaimStatus.UNCLAIMED);
        booth.setImageUrls(uploadedUrls);
        booth.addEvent(event);
        boothRepository.save(booth);

        contentConsentHistoryService.record(
                member,
                ContentConsentActionType.BOOTH_CREATE,
                requestDto.getConsentVersion().trim(),
                eventId,
                booth.getId(),
                null);

        return CompletableFuture.completedFuture(attachCooldownViewCount(BoothMapper.toResponseDto(booth)));
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> updateBooth(Long memberId, Long boothId, String boothData, List<MultipartFile> boothImages)
            throws JsonProcessingException {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        UpdateRequestDto requestDto = objectMapper.readValue(boothData, UpdateRequestDto.class);
        validateContentConsent(requestDto.getContentPolicyAgreed(), requestDto.getConsentVersion());
        requestDto.setLinks(normalizeLinksForPersistence(requestDto.getLinks()));

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        if (!isBoothManager(memberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to update this booth");
        }

        if (requestDto.getName() != null) booth.setName(requestDto.getName());
        if (requestDto.getTitle() != null) booth.setTitle(requestDto.getTitle());
        if (requestDto.getTeamNumber() != null) booth.setTeamNumber(trimToNull(requestDto.getTeamNumber()));
        if (requestDto.getDescription() != null) booth.setDescription(requestDto.getDescription());

        if (requestDto.getLinks() != null) {
            booth.getLinks().clear();
            int order = 0;
            for (LinkDto dto : requestDto.getLinks()) {
                if (dto == null) {
                    continue;
                }
                String label = dto.getLabel() != null ? dto.getLabel().trim() : "";
                String url = dto.getUrl() != null ? dto.getUrl().trim() : "";
                if (label.isEmpty() || url.isEmpty()) {
                    continue;
                }
                BoothLink link = new BoothLink();
                link.setBooth(booth);
                link.setLabel(label);
                link.setUrl(url);
                link.setSortOrder(order++);
                booth.getLinks().add(link);
            }
        }

        syncBoothGalleryOnUpdate(booth, boothId, requestDto, boothImages);

        Booth updated = boothRepository.save(booth);
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId));
        contentConsentHistoryService.record(
                member,
                ContentConsentActionType.BOOTH_UPDATE,
                requestDto.getConsentVersion().trim(),
                null,
                updated.getId(),
                null);
        return CompletableFuture.completedFuture(attachCooldownViewCount(BoothMapper.toResponseDto(updated)));
    }

    @Override
    @Transactional
    public void deleteBooth(Long memberId, Long boothId){
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        if (!isPrimaryOwner(memberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to delete this booth");
        }

        String boothIdStr = boothId.toString();

        List<EventBoothSlotAssignment> linkedAssignments = boothSlotAssignmentRepository.findByLinkedBooth_Id(boothId);
        for (EventBoothSlotAssignment assignment : linkedAssignments) {
            Event ev = assignment.getEvent();
            Long eid = ev != null ? ev.getId() : null;
            String slotId = assignment.getSlotId() != null ? assignment.getSlotId().trim() : "";
            assignment.setLinkedBooth(null);
            boothSlotAssignmentRepository.save(assignment);
            if (eid != null) {
                patchEventOrMapLayoutJson(
                        eid,
                        json -> mapLayoutPatcher.clearBoothSlotForAssignment(json, slotId, boothIdStr));
            }
        }

        /*
         * event_booth 연결 해제 + S3용 URL 스냅샷은
         * commentRepository / boothLikeRepository 등 @Modifying(clearAutomatically = true) 보다 먼저 수행한다.
         * 그렇지 않으면 영속성 컨텍스트가 비워져 booth가 detached 되고,
         * booth.getEvents()·getImageUrls() 등 lazy 초기화에서 LazyInitializationException이 난다.
         */
        List<Event> connectedEvents = new ArrayList<>(booth.getEvents());
        for (Event e : connectedEvents) {
            e.removeBooth(booth);
            booth.removeEvent(e);
            eventRepository.save(e);
        }

        final String titleImageForS3 = booth.getTitleImage();
        final List<String> galleryUrlsForS3 =
                booth.getImageUrls() != null ? new ArrayList<>(booth.getImageUrls()) : new ArrayList<>();
        final List<String> inlineMediaUrlsForS3 = extractS3Urls(booth.getDescription());

        List<Evaluation> evaluations =
                evaluationRepository.findByTargetTypeAndTargetId(EvaluationTargetType.BOOTH, boothId);
        if (!evaluations.isEmpty()) {
            evaluationRepository.deleteAll(evaluations);
        }

        List<EvaluationAssignment> assignments =
                evaluationAssignmentRepository.findByTargetTypeAndTargetId(EvaluationTargetType.BOOTH, boothId);
        if (!assignments.isEmpty()) {
            evaluationAssignmentRepository.deleteAll(assignments);
        }

        commentRepository.deleteRepliesByTargetTypeAndTargetId(TargetType.BOOTH, boothId);
        commentRepository.deleteRootsByTargetTypeAndTargetId(TargetType.BOOTH, boothId);

        boothLikeRepository.deleteByBooth_Id(boothId);
        boothOwnerMemberRepository.deleteAllByBoothId(boothId);

        boardService.deleteAllBoardsForBooth(boothId);

        Set<String> mediaUrlsForS3 = new LinkedHashSet<>();
        if (titleImageForS3 != null && !titleImageForS3.isEmpty()) {
            mediaUrlsForS3.add(titleImageForS3);
        }
        mediaUrlsForS3.addAll(galleryUrlsForS3);
        mediaUrlsForS3.addAll(inlineMediaUrlsForS3);
        for (String url : mediaUrlsForS3) {
            if (url != null && !url.isEmpty()) {
                s3AsyncService.deleteFile(url);
            }
        }

        boothRepository.delete(booth);
    }

    @Override
    public List<BoothResponseDto> getByMemberId(Long memberId){
        List<Booth> booths = new ArrayList<>(boothRepository.findAllByOwnerIdWithOwner(memberId));
        List<Long> coOwnedBoothIds = boothOwnerMemberRepository.findBoothIdsByMemberId(memberId);
        if (!coOwnedBoothIds.isEmpty()) {
            List<Booth> coOwned = boothRepository.findAllByIdInWithOwner(coOwnedBoothIds);
            java.util.Set<Long> seen = booths.stream().map(Booth::getId).collect(java.util.stream.Collectors.toSet());
            for (Booth b : coOwned) {
                if (b.getId() != null && seen.add(b.getId())) {
                    booths.add(b);
                }
            }
        }

        return booths.stream()
                .map(BoothMapper::toResponseDto)
                .map(this::attachCooldownViewCount)
                .toList();
    }

    @Override
    public Optional<List<BoothResponseDto>> getByEventId(Long eventId){
        Event event = eventRepository.findById(eventId).orElse(null);
        // This is an anonymous legacy endpoint. Preserve its existing empty-list
        // contract for absent events while making a private event indistinguishable
        // from an absent one.
        if (event == null || Boolean.FALSE.equals(event.getIsPublic())) {
            return Optional.of(List.of());
        }

        List<BoothResponseDto> boothDtos = boothRepository.findBoothDtosByEventId(eventId);
        boothDtos.forEach(dto -> applyPublicPrivacy(dto, false));
        return Optional.of(boothDtos);
    }

    @Override
    @Transactional(readOnly = true)
    public BoothResponseDto getBooth(Long memberId, Long boothId) {
        return getBooth(memberId, boothId, false);
    }

    @Override
    @Transactional(readOnly = true)
    public BoothResponseDto getBooth(Long memberId, Long boothId, boolean includeSessionViews) {

        Booth booth = boothRepository.findByIdWithOwner(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        if (isLinkedOnlyToPrivateEvents(booth) && !canAccessPrivateLinkedBooth(memberId, booth)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
        }

        BoothResponseDto dto = BoothMapper.toResponseDto(booth);
        boothCooldownViewSyncService.enrichBoothResponseDto(dto);
        boolean managedByRequester = isBoothManager(memberId, booth);
        dto.setOwnedByRequester(managedByRequester);
        applyPublicPrivacy(dto, managedByRequester);
        if (!managedByRequester) {
            dto.setEvents(booth.getEvents().stream()
                    .filter(event -> !Boolean.FALSE.equals(event.getIsPublic()))
                    .map(event -> EventSummaryDto.builder()
                            .id(event.getId())
                            .title(event.getTitle())
                            .build())
                    .collect(Collectors.toSet()));
        }
        return dto;
    }

    @Override
    @Transactional
    public CompletableFuture<BoothResponseDto> linkBoothToEvent(Long memberId, Long boothId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = member.getRole() != null && member.getRole().name().equals("ADMIN");
        boolean isOrganizer = eventRoleService.hasOrganizerRole(memberId, eventId);
        boolean isBoothOwnerRole = eventRoleService.hasBoothOwnerRole(memberId, eventId);

        // BOOTH_OWNER는 자신의 부스만 연결할 수 있도록 제한
        if (!isAdmin && !isOrganizer && !(isBoothOwnerRole && isBoothManager(memberId, booth))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to link this booth to the event");
        }

        // 다대다: 기존 연결을 제거하지 않고 다중 이벤트에 추가
        booth.addEvent(event);
        Booth saved = boothRepository.save(booth);
        return CompletableFuture.completedFuture(attachCooldownViewCount(BoothMapper.toResponseDto(saved)));
    }

    @Override
    @Transactional
    public void unlinkBoothFromEvent(Long memberId, Long boothId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found with id: " + eventId));

        // 이미 해당 이벤트에 연결되어 있지 않으면 아무 작업 안함
        if (!booth.getEvents().contains(event)) {
            return;
        }

        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = member.getRole() != null && member.getRole().name().equals("ADMIN");
        boolean isOrganizer = eventRoleService.hasOrganizerRole(memberId, event.getId());
        boolean isBoothOwnerRole = eventRoleService.hasBoothOwnerRole(memberId, event.getId());

        if (!isAdmin && !isOrganizer && !(isBoothOwnerRole && isBoothManager(memberId, booth))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Not authorized to unlink this booth from the event");
        }

        boothSlotAssignmentRepository
                .findByEvent_IdAndLinkedBooth_Id(eventId, boothId)
                .ifPresent(
                        assignment -> {
                            String slotId =
                                    assignment.getSlotId() != null
                                            ? assignment.getSlotId().trim()
                                            : "";
                            assignment.setLinkedBooth(null);
                            boothSlotAssignmentRepository.save(assignment);
                            String boothIdStr = boothId.toString();
                            patchEventOrMapLayoutJson(
                                    eventId,
                                    json ->
                                            mapLayoutPatcher.clearBoothSlotForAssignment(
                                                    json, slotId, boothIdStr));
                        });

        // 다대다: 해당 이벤트에서만 제거
        event.removeBooth(booth);
        booth.removeEvent(event);
        boothRepository.save(booth);
    }

    @Override
    public boolean isBoothOwner(Long memberId, Long boothId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        return isBoothManager(memberId, booth);
    }

    @Override
    public Optional<Long> findFirstLinkedEventId(Long boothId) {
        if (!boothRepository.existsById(boothId)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
        }
        return boothRepository.findFirstLinkedEventIdByBoothId(boothId);
    }

    @Override
    @Transactional
    public String uploadInlineImage(Long memberId, MultipartFile file) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND, "Member not found with id: " + memberId);
        }
        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "업로드할 이미지 파일이 없습니다.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미지 파일만 업로드할 수 있습니다.");
        }
        String pathPrefix = "booth_contents/m-" + memberId;
        return s3UploadUtil.uploadSync(file, pathPrefix, "");
    }

    @Override
    public List<BoothOwnerMemberDto> listCoOwners(Long memberId, Long boothId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        if (isLinkedOnlyToPrivateEvents(booth) && !canAccessPrivateLinkedBooth(memberId, booth)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId);
        }
        return boothOwnerMemberRepository.findByBooth_IdAndRoleType(boothId, BoothOwnerRoleType.CO_OWNER).stream()
                .map(
                        row -> BoothOwnerMemberDto.builder()
                                .memberId(row.getMember().getId())
                                .name(row.getMember().getName())
                                .profileImageUrl(row.getMember().getProfileImageUrl())
                                .build())
                .toList();
    }

    @Override
    @Transactional
    public void addCoOwner(Long requesterMemberId, Long boothId, Long targetMemberId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        if (!isPrimaryOwner(requesterMemberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Primary owner만 공동 소유자를 추가할 수 있습니다.");
        }
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        if (booth.getOwner() != null && booth.getOwner().getId().equals(targetMemberId)) {
            return;
        }
        if (boothOwnerMemberRepository.existsByBooth_IdAndMember_Id(boothId, targetMemberId)) {
            return;
        }
        BoothOwnerMember row = new BoothOwnerMember();
        row.setBooth(booth);
        row.setMember(target);
        row.setRoleType(BoothOwnerRoleType.CO_OWNER);
        boothOwnerMemberRepository.save(row);
    }

    @Override
    @Transactional
    public void removeCoOwner(Long requesterMemberId, Long boothId, Long targetMemberId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found with id: " + boothId));
        if (!isPrimaryOwner(requesterMemberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Primary owner만 공동 소유자를 제거할 수 있습니다.");
        }
        boothOwnerMemberRepository.deleteByBoothIdAndMemberId(boothId, targetMemberId);
    }

    /** MapLayout 행 또는 Event.mapLayout 중 존재하는 쪽에 JSON 패치를 반영합니다. */
    private void patchEventOrMapLayoutJson(Long eventId, UnaryOperator<String> patch) {
        Optional<MapLayout> mapOpt = mapLayoutRepository.findByEventId(eventId);
        if (mapOpt.isPresent()) {
            MapLayout layout = mapOpt.get();
            String cur = layout.getMapJson();
            String next = patch.apply(cur);
            if (next != null && !next.equals(cur)) {
                layout.setMapJson(next);
                mapLayoutRepository.save(layout);
            }
            return;
        }
        Event ev = eventRepository.findById(eventId).orElse(null);
        if (ev == null) {
            return;
        }
        String cur = ev.getMapLayout();
        if (cur == null || cur.isBlank()) {
            return;
        }
        String next = patch.apply(cur);
        if (next != null && !next.equals(cur)) {
            ev.setMapLayout(next);
            eventRepository.save(ev);
        }
    }

    private void syncBoothGalleryOnUpdate(
            Booth booth, Long boothId, UpdateRequestDto requestDto, List<MultipartFile> boothImages) {
        List<MultipartFile> newFiles =
                boothImages == null
                        ? List.of()
                        : boothImages.stream().filter(f -> f != null && !f.isEmpty()).toList();

        if (Boolean.TRUE.equals(requestDto.getClearGallery())) {
            persistBoothGalleryUrls(booth, List.of());
            return;
        }

        List<GalleryOrderItemDto> galleryOrder = requestDto.getGalleryOrder();
        if (galleryOrder != null && !galleryOrder.isEmpty()) {
            String pathPrefix = "booth_images/b-" + boothId;
            List<String> uploadedUrls =
                    newFiles.isEmpty() ? List.of() : s3UploadUtil.uploadSync(newFiles, pathPrefix, "");
            List<String> finalUrls = resolveGalleryUrlsFromOrder(galleryOrder, uploadedUrls);
            validateBoothGalleryUrlCount(finalUrls.size());
            persistBoothGalleryUrls(booth, finalUrls);
            return;
        }

        if (!newFiles.isEmpty()) {
            throw new ApiException(
                    ErrorCode.BAD_REQUEST,
                    "갤러리 순서(galleryOrder) 없이 파일만 전송할 수 없습니다. 기존 이미지가 삭제되지 않도록 클라이언트를 업데이트하세요.");
        }

        if (hasGalleryMetadataFallback(requestDto)) {
            List<String> finalUrls = resolveGalleryUrlsFromMetadata(requestDto.getThumbnail(), requestDto.getImages());
            if (!finalUrls.isEmpty()) {
                validateBoothGalleryUrlCount(finalUrls.size());
                persistBoothGalleryUrls(booth, finalUrls);
            }
        }
    }

    private boolean hasGalleryMetadataFallback(UpdateRequestDto requestDto) {
        if (requestDto.getThumbnail() != null && !requestDto.getThumbnail().trim().isEmpty()) {
            return true;
        }
        return requestDto.getImages() != null && !requestDto.getImages().isEmpty();
    }

    private List<String> resolveGalleryUrlsFromOrder(List<GalleryOrderItemDto> galleryOrder, List<String> uploadedUrls) {
        List<String> finalUrls = new ArrayList<>();
        for (GalleryOrderItemDto item : galleryOrder) {
            if (item == null || item.getType() == null) {
                continue;
            }
            String type = item.getType().trim().toLowerCase();
            if ("existing".equals(type)) {
                String url = item.getUrl() != null ? item.getUrl().trim() : "";
                if (!url.isEmpty() && !finalUrls.contains(url)) {
                    finalUrls.add(url);
                }
            } else if ("new".equals(type)) {
                Integer fileIndex = item.getFileIndex();
                if (fileIndex == null || fileIndex < 0 || fileIndex >= uploadedUrls.size()) {
                    throw new ApiException(ErrorCode.BAD_REQUEST, "갤러리 새 이미지 인덱스가 올바르지 않습니다.");
                }
                String url = uploadedUrls.get(fileIndex);
                if (url != null && !url.isEmpty() && !finalUrls.contains(url)) {
                    finalUrls.add(url);
                }
            }
        }
        return finalUrls;
    }

    private List<String> resolveGalleryUrlsFromMetadata(String thumbnail, List<String> images) {
        List<String> finalUrls = new ArrayList<>();
        if (thumbnail != null) {
            String cover = thumbnail.trim();
            if (!cover.isEmpty()) {
                finalUrls.add(cover);
            }
        }
        if (images != null) {
            for (String image : images) {
                if (image == null) {
                    continue;
                }
                String trimmed = image.trim();
                if (!trimmed.isEmpty() && !finalUrls.contains(trimmed)) {
                    finalUrls.add(trimmed);
                }
            }
        }
        return finalUrls;
    }

    private Set<String> collectBoothMediaUrls(Booth booth) {
        Set<String> urls = new LinkedHashSet<>();
        if (booth.getTitleImage() != null && !booth.getTitleImage().isEmpty()) {
            urls.add(booth.getTitleImage());
        }
        if (booth.getImageUrls() != null) {
            for (String url : booth.getImageUrls()) {
                if (url != null && !url.isEmpty()) {
                    urls.add(url);
                }
            }
        }
        return urls;
    }

    private void persistBoothGalleryUrls(Booth booth, List<String> orderedUrls) {
        Set<String> keep = new HashSet<>(orderedUrls);
        for (String previous : collectBoothMediaUrls(booth)) {
            if (!keep.contains(previous)) {
                s3AsyncService.deleteFile(previous);
            }
        }
        booth.setTitleImage(orderedUrls.isEmpty() ? null : orderedUrls.get(0));
        booth.setImageUrls(new ArrayList<>(orderedUrls));
    }

    private void validateBoothGalleryUrlCount(int count) {
        if (count > MAX_BOOTH_GALLERY_IMAGES) {
            throw new ApiException(
                    ErrorCode.BAD_REQUEST,
                    "부스 이미지는 최대 " + MAX_BOOTH_GALLERY_IMAGES + "장까지 등록할 수 있습니다.");
        }
    }

    private void validateBoothGalleryImageCount(List<MultipartFile> boothImages) {
        if (boothImages == null) {
            return;
        }
        long count = boothImages.stream().filter(f -> f != null && !f.isEmpty()).count();
        validateBoothGalleryUrlCount((int) count);
    }

    private void validateContentConsent(Boolean contentPolicyAgreed, String consentVersion) {
        if (!Boolean.TRUE.equals(contentPolicyAgreed)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "콘텐츠 권리 동의가 필요합니다.");
        }
        if (consentVersion == null || consentVersion.trim().isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "동의 버전 정보가 필요합니다.");
        }
    }

    private List<LinkDto> normalizeLinksForPersistence(List<LinkDto> links) {
        if (links == null) {
            return null;
        }
        return links.stream()
                .filter(dto -> dto != null)
                .map(dto -> {
                    String label = dto.getLabel() != null ? dto.getLabel().trim() : "";
                    String url = dto.getUrl() != null ? dto.getUrl().trim() : "";
                    if (label.isEmpty() || url.isEmpty()) {
                        return null;
                    }
                    if (label.length() > MAX_LINK_LABEL_LENGTH) {
                        throw new ApiException(ErrorCode.BAD_REQUEST, "링크 라벨은 80자 이하로 입력해주세요.");
                    }
                    if (url.length() > MAX_LINK_URL_LENGTH) {
                        throw new ApiException(ErrorCode.BAD_REQUEST, "링크 URL은 2048자 이하로 입력해주세요.");
                    }
                    return new LinkDto(label, url);
                })
                .filter(dto -> dto != null)
                .collect(Collectors.toList());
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

    private boolean isPrimaryOwner(Long memberId, Booth booth) {
        if (memberId == null || booth == null || booth.getOwner() == null || booth.getOwner().getId() == null) {
            return false;
        }
        return booth.getOwner().getId().equals(memberId);
    }

    private boolean isBoothManager(Long memberId, Booth booth) {
        if (memberId == null || booth == null || booth.getId() == null) {
            return false;
        }
        if (isPrimaryOwner(memberId, booth)) {
            return true;
        }
        return boothOwnerMemberRepository.existsByBoothMemberAndRole(booth.getId(), memberId, BoothOwnerRoleType.CO_OWNER);
    }

    private boolean isLinkedOnlyToPrivateEvents(Booth booth) {
        return !booth.getEvents().isEmpty()
                && booth.getEvents().stream().allMatch(event -> Boolean.FALSE.equals(event.getIsPublic()));
    }

    private boolean canAccessPrivateLinkedBooth(Long memberId, Booth booth) {
        if (memberId == null) {
            return false;
        }
        if (isBoothManager(memberId, booth)) {
            return true;
        }
        boolean isAdmin = memberRepository.findById(memberId)
                .map(member -> member.getRole() == Role.ADMIN)
                .orElse(false);
        if (isAdmin) {
            return true;
        }
        return booth.getEvents().stream()
                .filter(event -> Boolean.FALSE.equals(event.getIsPublic()))
                .map(Event::getId)
                .filter(java.util.Objects::nonNull)
                .anyMatch(eventId -> eventRoleService.hasOrganizerRole(memberId, eventId)
                        || eventRoleService.hasStaffRole(memberId, eventId));
    }
}
