package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.entity.BoothClaimStatus;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothService;
import CS.back.domain.dashboard.service.DashboardService;
import CS.back.domain.event.dto.ApproveBoothSlotRequestDto;
import CS.back.domain.event.dto.BoothSlotAssignmentResponseDto;
import CS.back.domain.event.dto.LinkBoothToSlotRequestDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;
import CS.back.domain.event.dto.ParticipationRequestResponseDto;
import CS.back.domain.event.entity.BoothSlotInviteToken;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventBoothSlotAssignment;
import CS.back.domain.event.entity.EventParticipationRequest;
import CS.back.domain.event.entity.ParticipationRequestStatus;
import CS.back.domain.event.repository.BoothSlotInviteTokenRepository;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventParticipationRequestRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.map.dto.MapLayoutDto;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventParticipationServiceImpl implements EventParticipationService {

    private final EventParticipationRequestRepository participationRequestRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final BoothSlotInviteTokenRepository boothSlotInviteTokenRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final BoothRepository boothRepository;
    private final EventRoleService eventRoleService;
    private final BoothService boothService;
    private final MapLayoutRepository mapLayoutRepository;
    private final ReactFlowMapLayoutPatcher mapLayoutPatcher;
    private final DashboardService dashboardService;

    @Override
    @Transactional
    public ParticipationRequestResponseDto createParticipationRequest(Long memberId, Long eventId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        if (Boolean.TRUE.equals(event.getInviteOnly())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "초대 전용 이벤트에서는 참가 신청을 보낼 수 없습니다.");
        }

        if (eventRoleService.hasBoothOwnerRole(memberId, eventId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 부스 운영자 역할이 있습니다.");
        }

        EventParticipationRequest existing =
                participationRequestRepository.findByEvent_IdAndMember_Id(eventId, memberId).orElse(null);

        if (existing != null) {
            if (existing.getStatus() == ParticipationRequestStatus.PENDING) {
                return toDto(existing);
            }
            if (existing.getStatus() == ParticipationRequestStatus.APPROVED) {
                if (eventRoleService.hasBoothOwnerRole(memberId, eventId)) {
                    throw new ApiException(ErrorCode.BAD_REQUEST, "이미 승인된 요청입니다.");
                }
                // DB는 APPROVED인데 역할은 없는 불일치(역할만 제거된 과거 데이터 등) → 정리 후 재신청 허용
                afterBoothOwnerRoleRemoved(eventId, memberId);
                existing =
                        participationRequestRepository
                                .findByEvent_IdAndMember_Id(eventId, memberId)
                                .orElse(null);
            }
            if (existing != null) {
                existing.setStatus(ParticipationRequestStatus.PENDING);
                participationRequestRepository.save(existing);
                return toDto(existing);
            }
        }

        EventParticipationRequest req = new EventParticipationRequest();
        req.setEvent(event);
        req.setMember(member);
        req.setStatus(ParticipationRequestStatus.PENDING);
        participationRequestRepository.save(req);
        return toDto(req);
    }

    @Override
    public Optional<ParticipationRequestResponseDto> getMyPendingRequest(Long memberId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        return participationRequestRepository
                .findByEvent_IdAndMember_Id(eventId, memberId)
                .filter(r -> r.getStatus() == ParticipationRequestStatus.PENDING)
                .map(this::toDto);
    }

    @Override
    public List<ParticipationRequestResponseDto> listPendingRequests(Long operatorMemberId, Long eventId) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        return participationRequestRepository
                .findByEventIdAndStatus(eventId, ParticipationRequestStatus.PENDING)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void withdrawOwnRequest(Long memberId, Long eventId) {
        EventParticipationRequest req =
                participationRequestRepository.findByEvent_IdAndMember_Id(eventId, memberId).orElse(null);
        if (req == null || req.getStatus() != ParticipationRequestStatus.PENDING) {
            return;
        }
        req.setStatus(ParticipationRequestStatus.CANCELLED);
        participationRequestRepository.save(req);
    }

    @Override
    @Transactional
    public void dismissRequest(Long operatorMemberId, Long eventId, Long targetMemberId) {
        EventParticipationRequest req = participationRequestRepository
                .findByEvent_IdAndMember_Id(eventId, targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "요청을 찾을 수 없습니다."));
        if (req.getStatus() != ParticipationRequestStatus.PENDING) {
            return;
        }
        req.setStatus(ParticipationRequestStatus.REJECTED);
        participationRequestRepository.save(req);
    }

    @Override
    @Transactional
    public void approveWithSlot(Long operatorMemberId, Long eventId, ApproveBoothSlotRequestDto dto) {
        Long targetMemberId = dto.getTargetMemberId();
        String slotId = dto.getSlotId().trim();

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        EventParticipationRequest req = participationRequestRepository
                .findByEvent_IdAndMember_Id(eventId, targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "대기 중인 승인 요청이 없습니다."));
        if (req.getStatus() != ParticipationRequestStatus.PENDING) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "대기 중인 승인 요청이 없습니다.");
        }

        if (eventRoleService.hasBoothOwnerRole(targetMemberId, eventId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 부스 운영자입니다.");
        }

        boothSlotAssignmentRepository
                .findByEvent_IdAndSlotId(eventId, slotId)
                .ifPresent(
                        a -> {
                            if (!a.getMember().getId().equals(targetMemberId)) {
                                throw new ApiException(ErrorCode.BAD_REQUEST, "이미 다른 회원에게 배정된 칸입니다.");
                            }
                        });

        boothSlotAssignmentRepository
                .findByEvent_IdAndMember_Id(eventId, targetMemberId)
                .ifPresent(
                        a -> {
                            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 배정된 칸이 있습니다.");
                        });

        eventRoleService.assignRole(operatorMemberId, eventId, targetMemberId, "BOOTH_OWNER");

        EventBoothSlotAssignment assignment = new EventBoothSlotAssignment();
        assignment.setEvent(event);
        assignment.setSlotId(slotId);
        assignment.setMember(target);
        boothSlotAssignmentRepository.save(assignment);

        req.setStatus(ParticipationRequestStatus.APPROVED);
        participationRequestRepository.save(req);

        String memberLabel = target.getName() != null ? target.getName().trim() : "";
        patchEventOrMapLayoutJson(
                eventId,
                json ->
                        mapLayoutPatcher.patchBoothSlotNodeForMemberAssignment(
                                json, slotId, memberLabel));
    }

    @Override
    public List<BoothSlotAssignmentResponseDto> listSlotAssignments(Long operatorMemberId, Long eventId) {
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        return boothSlotAssignmentRepository.findByEvent_Id(eventId).stream()
                .map(
                        a -> {
                            Member m = a.getMember();
                            String name = m != null && m.getName() != null ? m.getName().trim() : "";
                            return new BoothSlotAssignmentResponseDto(
                                    a.getSlotId(),
                                    m != null ? m.getId() : null,
                                    a.getLinkedBooth() != null ? a.getLinkedBooth().getId() : null,
                                    name);
                        })
                .collect(Collectors.toList());
    }

    @Override
    public Optional<BoothSlotAssignmentResponseDto> getMySlotAssignment(Long memberId, Long eventId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        return boothSlotAssignmentRepository
                .findByEvent_IdAndMember_Id(eventId, memberId)
                .map(
                        a -> {
                            Member m = a.getMember();
                            String name = m != null && m.getName() != null ? m.getName().trim() : "";
                            return new BoothSlotAssignmentResponseDto(
                                    a.getSlotId(),
                                    m != null ? m.getId() : null,
                                    a.getLinkedBooth() != null ? a.getLinkedBooth().getId() : null,
                                    name);
                        });
    }

    @Override
    @Transactional
    public LinkBoothToSlotResponseDto linkBoothToAssignedSlot(Long memberId, Long eventId, LinkBoothToSlotRequestDto dto) {
        Long boothId = dto.getBoothId();

        EventBoothSlotAssignment assignment =
                boothSlotAssignmentRepository
                        .findByEvent_IdAndMember_Id(eventId, memberId)
                        .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "배정된 부스 칸이 없습니다."));

        if (assignment.getLinkedBooth() != null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 부스가 연결되었습니다.");
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (!boothService.isBoothOwner(memberId, boothId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인 소유의 부스만 연결할 수 있습니다.");
        }

        BoothResponseDto linked = boothService.linkBoothToEvent(memberId, boothId, eventId).join();

        Booth managed = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        assignment.setLinkedBooth(managed);
        boothSlotAssignmentRepository.save(assignment);

        String assignSlotId = assignment.getSlotId();
        patchEventOrMapLayoutJson(
                eventId, json -> mapLayoutPatcher.patchBoothSlotNode(json, assignSlotId, managed));

        MapLayoutDto mapLayoutDto = buildLatestMapLayoutDto(eventId);

        return new LinkBoothToSlotResponseDto(linked, mapLayoutDto);
    }

    @Override
    @Transactional
    public LinkBoothToSlotResponseDto linkBoothToSlotForOrganizer(
            Long operatorMemberId, Long eventId, String slotId, LinkBoothToSlotRequestDto dto) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        String trimmed = slotId != null ? slotId.trim() : "";
        if (trimmed.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "slotId가 필요합니다.");
        }

        Long boothId = dto.getBoothId();
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (booth.getEvents() == null || !booth.getEvents().contains(event)) {
            event.addBooth(booth);
            boothRepository.save(booth);
        }

        boothSlotAssignmentRepository
                .findByEvent_IdAndLinkedBooth_Id(eventId, boothId)
                .ifPresent(
                        existing -> {
                            String existingSlot =
                                    existing.getSlotId() != null ? existing.getSlotId().trim() : "";
                            if (!trimmed.equals(existingSlot)) {
                                throw new ApiException(
                                        ErrorCode.BAD_REQUEST,
                                        "이 부스는 이미 다른 칸에 연결되어 있습니다. 기존 칸에서 할당 해제한 뒤 다시 시도해 주세요.");
                            }
                        });

        EventBoothSlotAssignment assignment =
                boothSlotAssignmentRepository.findByEvent_IdAndSlotId(eventId, trimmed).orElse(null);
        if (assignment == null) {
            Member boothOwner = booth.getOwner();
            if (boothOwner == null || boothOwner.getId() == null) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "부스 소유자 정보가 없어 슬롯 배정을 생성할 수 없습니다.");
            }
            boolean templateBooth = booth.getClaimStatus() == BoothClaimStatus.UNCLAIMED;
            if (!templateBooth) {
                EventBoothSlotAssignment ownerAssignment =
                        boothSlotAssignmentRepository
                                .findByEvent_IdAndMember_Id(eventId, boothOwner.getId())
                                .orElse(null);
                if (ownerAssignment != null && !trimmed.equals(ownerAssignment.getSlotId())) {
                    throw new ApiException(
                            ErrorCode.BAD_REQUEST,
                            "현재 부스 소유자는 이미 다른 슬롯에 배정되어 있습니다. 기존 배정을 해제하거나 소유권 이전 후 다시 시도해 주세요.");
                }
                assignment = ownerAssignment != null ? ownerAssignment : new EventBoothSlotAssignment();
            } else {
                assignment = new EventBoothSlotAssignment();
            }
            assignment.setEvent(event);
            assignment.setSlotId(trimmed);
            assignment.setMember(boothOwner);
        }
        assignment.setLinkedBooth(booth);
        boothSlotAssignmentRepository.save(assignment);

        patchEventOrMapLayoutJson(eventId, json -> mapLayoutPatcher.patchBoothSlotNode(json, trimmed, booth));

        MapLayoutDto mapLayoutDto = buildLatestMapLayoutDto(eventId);
        BoothResponseDto linked = BoothMapper.toResponseDto(booth);
        linked.setCooldownViewCount(dashboardService.countCooldownAppliedBoothViews(booth.getId()));
        return new LinkBoothToSlotResponseDto(linked, mapLayoutDto);
    }

    @Override
    @Transactional
    public void clearSlotLinkForOrganizer(Long operatorMemberId, Long eventId, String slotId) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        String trimmed = slotId != null ? slotId.trim() : "";
        if (trimmed.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "slotId가 필요합니다.");
        }

        EventBoothSlotAssignment assignment =
                boothSlotAssignmentRepository
                        .findByEvent_IdAndSlotId(eventId, trimmed)
                        .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "해당 슬롯 배정을 찾을 수 없습니다."));

        Booth linked = assignment.getLinkedBooth();

        String linkedBoothIdStr = linked != null ? linked.getId().toString() : null;
        patchEventOrMapLayoutJson(
                eventId,
                json -> {
                    String next = json;
                    if (linkedBoothIdStr != null && !linkedBoothIdStr.isBlank()) {
                        next = mapLayoutPatcher.clearBoothNodesByLinkedBoothId(next, linkedBoothIdStr);
                    }
                    return mapLayoutPatcher.clearBoothSlotNode(next, trimmed);
                });

        // 배정 자체는 유지해야 부스 운영자가 나중에 다시 연결할 수 있음
        assignment.setLinkedBooth(null);
        boothSlotAssignmentRepository.save(assignment);
    }

    @Override
    @Transactional
    public void resetSlotInviteReservationForOrganizer(Long operatorMemberId, Long eventId, String slotId) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        String trimmed = slotId != null ? slotId.trim() : "";
        if (trimmed.isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "slotId가 필요합니다.");
        }

        EventBoothSlotAssignment assignment =
                boothSlotAssignmentRepository.findByEvent_IdAndSlotId(eventId, trimmed).orElse(null);
        if (assignment == null) {
            return;
        }
        if (assignment.getLinkedBooth() != null) {
            throw new ApiException(
                    ErrorCode.BAD_REQUEST,
                    "먼저 「할당 해제(빈 부스로)」로 부스 연결을 끊은 뒤, 초대·배정을 초기화할 수 있습니다.");
        }

        Long targetMemberId = assignment.getMember().getId();

        revokeActiveUnusedInviteTokensForSlot(eventId, trimmed);

        if (eventRoleService.hasBoothOwnerRole(targetMemberId, eventId)) {
            eventRoleService.removeRole(operatorMemberId, eventId, targetMemberId);
        } else {
            boothSlotAssignmentRepository.delete(assignment);
            patchEventOrMapLayoutJson(
                    eventId, json -> mapLayoutPatcher.clearBoothSlotForAssignment(json, trimmed, null));
        }
    }

    private void revokeActiveUnusedInviteTokensForSlot(Long eventId, String slotIdTrimmed) {
        List<BoothSlotInviteToken> active =
                boothSlotInviteTokenRepository.findByEvent_IdAndSlotIdAndUsedAtIsNullAndRevokedAtIsNull(
                        eventId, slotIdTrimmed);
        if (active.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (BoothSlotInviteToken t : active) {
            t.setRevokedAt(now);
        }
        boothSlotInviteTokenRepository.saveAll(active);
    }

    @Override
    @Transactional
    public void afterBoothOwnerRoleRemoved(Long eventId, Long targetMemberId) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));

        participationRequestRepository
                .findByEvent_IdAndMember_Id(eventId, targetMemberId)
                .ifPresent(
                        req -> {
                            if (req.getStatus() == ParticipationRequestStatus.APPROVED) {
                                req.setStatus(ParticipationRequestStatus.CANCELLED);
                                participationRequestRepository.save(req);
                            }
                        });

        List<EventBoothSlotAssignment> memberAssignments =
                boothSlotAssignmentRepository.findAllByEvent_IdAndMember_Id(eventId, targetMemberId);
        for (EventBoothSlotAssignment assignment : memberAssignments) {
            String slotId =
                    assignment.getSlotId() != null ? assignment.getSlotId().trim() : "";
            Booth linked = assignment.getLinkedBooth();
            String linkedBoothIdStr = linked != null ? linked.getId().toString() : null;
            boothSlotAssignmentRepository.delete(assignment);
            revokeActiveUnusedInviteTokensForSlot(eventId, slotId);
            patchEventOrMapLayoutJson(
                    eventId,
                    json ->
                            mapLayoutPatcher.clearBoothSlotForAssignment(
                                    json, slotId, linkedBoothIdStr));
            // 슬롯에 연결된 부스는 소유자와 무관하게 이벤트에서 분리(주최자 연결 등)
            if (linked != null && linked.getClaimStatus() != BoothClaimStatus.UNCLAIMED) {
                event.removeBooth(linked);
                boothRepository.save(linked);
            }
        }

        // event.getBooths() 기준으로 분리 — booth.getEvents().contains(event)는 엔티티 동일성으로
        // 거의 항상 false가 되어 event_booth가 비워지지 않던 문제를 피한다.
        List<Booth> ownerBoothsToDetach = new ArrayList<>();
        for (Booth booth : new ArrayList<>(event.getBooths())) {
            if (booth.getOwner() == null) {
                continue;
            }
            if (!booth.getOwner().getId().equals(targetMemberId)) {
                continue;
            }
            ownerBoothsToDetach.add(booth);
        }
        for (Booth booth : ownerBoothsToDetach) {
            String boothIdStr = booth.getId().toString();
            // 슬롯에 연결된 표현은 위에서 정리됐을 수 있음 — 맵에만 남은 실제 부스 노드(id=부스 id)·linked 참조 제거
            patchEventOrMapLayoutJson(
                    eventId, json -> mapLayoutPatcher.clearBoothNodesByLinkedBoothId(json, boothIdStr));
            patchEventOrMapLayoutJson(
                    eventId,
                    json -> mapLayoutPatcher.removeBoothSlotNodesForAssignment(json, boothIdStr, null));
            event.removeBooth(booth);
            boothRepository.save(booth);
        }

        eventRepository.save(event);
    }

    /**
     * 배치도는 {@link MapLayout} 행 또는 {@link Event#getMapLayout()} 한쪽에만 있을 수 있습니다.
     * 편집기가 예전 경로로 Event에만 저장한 경우에도 승인·연결 시 동일 JSON이 갱신되도록 합니다.
     */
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

    private ParticipationRequestResponseDto toDto(EventParticipationRequest r) {
        Member m = r.getMember();
        String name = m.getName() != null ? m.getName() : "";
        String at = r.getCreatedAt() != null
                ? r.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                : "";
        return new ParticipationRequestResponseDto(
                m.getId(), name, r.getStatus(), at);
    }
}
