package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.consent.entity.ContentConsentActionType;
import CS.back.domain.consent.service.ContentConsentHistoryService;
import CS.back.domain.event.dto.BoothSlotInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintResponseDto;
import CS.back.domain.event.dto.BoothSlotInvitePreviewDto;
import CS.back.domain.event.dto.EventCategoryDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;
import CS.back.domain.event.entity.BoothCategoryDefinition;
import CS.back.domain.event.entity.BoothSlotInviteToken;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventBoothSlotAssignment;
import CS.back.domain.event.repository.BoothSlotInviteTokenRepository;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.util.BoothSlotInviteTokenHasher;
import CS.back.domain.map.dto.MapLayoutDto;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoothSlotInviteServiceImpl implements BoothSlotInviteService {
    private static final int DEFAULT_EXPIRES_HOURS = 168;
    private static final List<Integer> ALLOWED_EXPIRES_HOURS = List.of(1, 24, 72, 168);

    private final BoothSlotInviteTokenRepository inviteTokenRepository;
    private final EventRepository eventRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final MemberRepository memberRepository;
    private final BoothRepository boothRepository;
    private final EventRoleService eventRoleService;
    private final BoothService boothService;
    private final ContentConsentHistoryService contentConsentHistoryService;
    private final MapLayoutRepository mapLayoutRepository;
    private final ReactFlowMapLayoutPatcher mapLayoutPatcher;

    @Override
    @Transactional
    public BoothSlotInviteMintResponseDto mint(Long operatorMemberId, Long eventId, BoothSlotInviteMintRequestDto dto) {
        Member operator = memberRepository
                .findById(operatorMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = operator.getRole() == Role.ADMIN;
        if (!isAdmin && !eventRoleService.hasOrganizerRole(operatorMemberId, eventId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "초대 링크는 주최자만 발급할 수 있습니다.");
        }

        Event event = eventRepository
                .findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        String slotId = dto.getSlotId() != null ? dto.getSlotId().trim() : "";
        if (slotId.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "slotId가 필요합니다.");
        }

        boothSlotAssignmentRepository
                .findByEvent_IdAndSlotId(eventId, slotId)
                .ifPresent(
                        a -> {
                            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 배정된 부스 칸에는 초대 링크를 만들 수 없습니다.");
                        });

        List<BoothSlotInviteToken> active =
                inviteTokenRepository.findByEvent_IdAndSlotIdAndUsedAtIsNullAndRevokedAtIsNull(eventId, slotId);
        LocalDateTime now = LocalDateTime.now();
        for (BoothSlotInviteToken t : active) {
            t.setRevokedAt(now);
        }
        inviteTokenRepository.saveAll(active);

        String raw = BoothSlotInviteTokenHasher.newRawToken();
        String hash = BoothSlotInviteTokenHasher.sha256Hex(raw);
        int expiresHours = resolveExpiresHours(dto.getExpiresInHours());

        BoothSlotInviteToken entity = new BoothSlotInviteToken();
        entity.setEvent(event);
        entity.setSlotId(slotId);
        entity.setTokenHash(hash);
        entity.setExpiresAt(now.plusHours(expiresHours));
        inviteTokenRepository.save(entity);

        return new BoothSlotInviteMintResponseDto(raw);
    }

    @Override
    @Transactional
    public void revoke(Long operatorMemberId, Long eventId, String rawToken) {
        Member operator = memberRepository
                .findById(operatorMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = operator.getRole() == Role.ADMIN;
        if (!isAdmin && !eventRoleService.hasOrganizerRole(operatorMemberId, eventId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "초대 링크는 주최자만 철회할 수 있습니다.");
        }
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothSlotInviteToken token = inviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);
        if (token.getEvent() == null || !eventId.equals(token.getEvent().getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "해당 이벤트의 초대 링크만 철회할 수 있습니다.");
        }
        if (token.getUsedAt() != null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 사용된 초대 링크는 철회할 수 없습니다.");
        }
        if (token.getRevokedAt() != null) {
            return;
        }
        token.setRevokedAt(LocalDateTime.now());
        inviteTokenRepository.save(token);
    }

    @Override
    public BoothSlotInvitePreviewDto preview(String rawToken) {
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothSlotInviteToken token =
                inviteTokenRepository.findByTokenHash(hash).orElseThrow(this::invalidInvite);

        if (!isTokenUsable(token)) {
            throw invalidInvite();
        }

        Event event = token.getEvent();
        if (event == null) {
            throw invalidInvite();
        }

        List<EventCategoryDto> categories = new ArrayList<>();
        if (event.getBoothCategories() != null) {
            for (BoothCategoryDefinition d : event.getBoothCategories()) {
                if (d.getLabel() == null || d.getLabel().isBlank()) {
                    continue;
                }
                categories.add(new EventCategoryDto(d.getLabel(), d.getColorHex()));
            }
        }

        return new BoothSlotInvitePreviewDto(
                event.getId(),
                event.getTitle(),
                token.getSlotId(),
                categories,
                Boolean.TRUE.equals(event.getInviteOnly()));
    }

    private ApiException invalidInvite() {
        return new ApiException(ErrorCode.BAD_REQUEST, "유효하지 않거나 만료된 초대 링크입니다.");
    }

    @Override
    @Transactional
    public LinkBoothToSlotResponseDto claim(Long memberId, BoothSlotInviteClaimRequestDto dto) {
        if (!Boolean.TRUE.equals(dto.getContentPolicyAgreed())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "콘텐츠 권리 동의가 필요합니다.");
        }
        if (dto.getConsentVersion() == null || dto.getConsentVersion().trim().isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "동의 버전 정보가 필요합니다.");
        }

        String hash = BoothSlotInviteTokenHasher.sha256Hex(dto.getToken());
        BoothSlotInviteToken token =
                inviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);

        if (!isTokenUsable(token)) {
            throw invalidInvite();
        }

        Event event = token.getEvent();
        if (event == null) {
            throw invalidInvite();
        }
        Long eventId = event.getId();
        String slotId = token.getSlotId() != null ? token.getSlotId().trim() : "";
        if (slotId.isEmpty()) {
            throw invalidInvite();
        }
        String slotCategory = resolveSlotCategory(eventId, slotId);

        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        if (eventRoleService.hasBoothOwnerRole(memberId, eventId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 이 이벤트의 부스 운영자입니다.");
        }

        boothSlotAssignmentRepository
                .findByEvent_IdAndMember_Id(eventId, memberId)
                .ifPresent(
                        a -> {
                            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 배정된 부스 칸이 있습니다.");
                        });

        boothSlotAssignmentRepository
                .findByEvent_IdAndSlotId(eventId, slotId)
                .ifPresent(
                        a -> {
                            if (!a.getMember().getId().equals(memberId)) {
                                throw new ApiException(ErrorCode.BAD_REQUEST, "이미 다른 회원에게 배정된 칸입니다.");
                            }
                        });

        eventRoleService.assignRole(memberId, eventId, memberId, "BOOTH_OWNER");

        EventBoothSlotAssignment assignment = new EventBoothSlotAssignment();
        assignment.setEvent(event);
        assignment.setSlotId(slotId);
        assignment.setMember(member);
        boothSlotAssignmentRepository.save(assignment);

        String memberLabel = member.getName() != null ? member.getName().trim() : "";
        patchEventOrMapLayoutJson(
                eventId,
                json ->
                        mapLayoutPatcher.patchBoothSlotNodeForMemberAssignment(json, slotId, memberLabel));

        Booth booth = boothRepository
                .findById(dto.getBoothId())
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (!boothService.isBoothOwner(memberId, booth.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인 소유의 부스만 연결할 수 있습니다.");
        }

        String requestedCategory = dto.getCategory() != null ? dto.getCategory().trim() : "";
        String effectiveCategory = !requestedCategory.isBlank() ? requestedCategory : slotCategory;
        applyCategoryIfAllowed(booth, event, effectiveCategory);

        BoothResponseDto linked = boothService.linkBoothToEvent(memberId, booth.getId(), eventId).join();

        Booth managed =
                boothRepository.findById(booth.getId()).orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        assignment.setLinkedBooth(managed);
        boothSlotAssignmentRepository.save(assignment);

        patchEventOrMapLayoutJson(eventId, json -> mapLayoutPatcher.patchBoothSlotNode(json, slotId, managed));

        token.setUsedAt(LocalDateTime.now());
        token.setUsedByMember(member);
        inviteTokenRepository.save(token);

        contentConsentHistoryService.record(
                member,
                ContentConsentActionType.BOOTH_SLOT_INVITE_CLAIM,
                dto.getConsentVersion().trim(),
                eventId,
                managed.getId(),
                slotId);

        MapLayoutDto mapLayoutDto = buildLatestMapLayoutDto(eventId);
        return new LinkBoothToSlotResponseDto(linked, mapLayoutDto);
    }

    private void applyCategoryIfAllowed(Booth booth, Event event, String categoryRaw) {
        if (categoryRaw == null || categoryRaw.isBlank()) {
            return;
        }
        String t = categoryRaw.trim();
        if (t.length() > 120) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "카테고리 길이가 너무 깁니다.");
        }
        List<String> allowed =
                event.getBoothCategories() != null
                        ? event.getBoothCategories().stream()
                                .map(BoothCategoryDefinition::getLabel)
                                .filter(l -> l != null && !l.isBlank())
                                .toList()
                        : List.of();
        if (!allowed.isEmpty() && !allowed.contains(t)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이벤트에 정의되지 않은 카테고리입니다.");
        }
        booth.setCategory(t);
        boothRepository.save(booth);
    }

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

    private MapLayoutDto buildLatestMapLayoutDto(Long eventId) {
        return mapLayoutRepository
                .findByEventId(eventId)
                .map(
                        l ->
                                MapLayoutDto.builder()
                                        .id(l.getId())
                                        .eventId(l.getEvent().getId())
                                        .mapJson(l.getMapJson())
                                        .build())
                .orElseGet(
                        () ->
                                eventRepository
                                        .findById(eventId)
                                        .filter(
                                                e ->
                                                        e.getMapLayout() != null
                                                                && !e.getMapLayout().isBlank())
                                        .map(
                                                e ->
                                                        MapLayoutDto.builder()
                                                                .id(null)
                                                                .eventId(eventId)
                                                                .mapJson(e.getMapLayout())
                                                                .build())
                                        .orElse(null));
    }

    private String resolveSlotCategory(Long eventId, String slotId) {
        Optional<MapLayout> mapOpt = mapLayoutRepository.findByEventId(eventId);
        if (mapOpt.isPresent()) {
            String c = mapLayoutPatcher.findBoothSlotCategory(mapOpt.get().getMapJson(), slotId);
            if (c != null && !c.isBlank()) {
                return c;
            }
        }
        return eventRepository
                .findById(eventId)
                .map(Event::getMapLayout)
                .map(json -> mapLayoutPatcher.findBoothSlotCategory(json, slotId))
                .filter(c -> c != null && !c.isBlank())
                .orElse(null);
    }

    private boolean isTokenUsable(BoothSlotInviteToken token) {
        if (token.getUsedAt() != null || token.getRevokedAt() != null) {
            return false;
        }
        LocalDateTime expiresAt = token.getExpiresAt();
        return expiresAt == null || LocalDateTime.now().isBefore(expiresAt);
    }

    private int resolveExpiresHours(Integer requestedHours) {
        if (requestedHours == null) {
            return DEFAULT_EXPIRES_HOURS;
        }
        if (!ALLOWED_EXPIRES_HOURS.contains(requestedHours)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "만료시간은 1시간/24시간/3일/7일 중에서 선택해 주세요.");
        }
        return requestedHours;
    }
}
