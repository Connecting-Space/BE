package CS.back.domain.event.service;

import CS.back.domain.event.dto.EventMemberLookupDto;
import CS.back.domain.event.dto.EventRoleDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import CS.back.domain.event.entity.EventRoleType;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class EventRoleServiceImpl implements EventRoleService {

    private final EventRoleRepository eventRoleRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final EventParticipationService eventParticipationService;

    @PersistenceContext
    private EntityManager em;

    public EventRoleServiceImpl(
            EventRoleRepository eventRoleRepository,
            EventRepository eventRepository,
            MemberRepository memberRepository,
            @Lazy EventParticipationService eventParticipationService) {
        this.eventRoleRepository = eventRoleRepository;
        this.eventRepository = eventRepository;
        this.memberRepository = memberRepository;
        this.eventParticipationService = eventParticipationService;
    }

    @Override
    @Transactional
    public EventRole assignRole(Long operatorMemberId, Long eventId, Long targetMemberId, String role) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        Member member = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        EventRoleType type;
        try {
            type = EventRoleType.valueOf(role);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Invalid role: " + role);
        }
        EventRole eventRole = new EventRole(member, event, type);
        try {
            eventRoleRepository.save(eventRole);
            // 강제 플러시로 즉시 DB에 반영하여 중복 예외를 확인
            em.flush();
            return eventRole;
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Role already assigned to this member for the event");
        }
    }

    @Override
    @Transactional
    public EventRole changeRole(Long operatorMemberId, Long eventId, Long targetMemberId, String role) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        EventRoleId id = new EventRoleId(targetMemberId, eventId);
        EventRole er = eventRoleRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Role not found"));

        EventRoleType previousRole = er.getRole();

        EventRoleType type;
        try {
            type = EventRoleType.valueOf(role);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "Invalid role: " + role);
        }

        er.setRole(type);
        EventRole saved = eventRoleRepository.save(er);
        if (previousRole == EventRoleType.BOOTH_OWNER && type != EventRoleType.BOOTH_OWNER) {
            eventParticipationService.afterBoothOwnerRoleRemoved(eventId, targetMemberId);
        }
        return saved;
    }

    @Override
    @Transactional
    public void removeRole(Long operatorMemberId, Long eventId, Long targetMemberId) {
        if (!memberRepository.existsById(operatorMemberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        EventRoleId id = new EventRoleId(targetMemberId, eventId);
        EventRole er = eventRoleRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Role not found"));

        EventRoleType previousRole = er.getRole();

        // 양방향 해제
        if (er.getEvent() != null) er.getEvent().removeEventRole(er);
        if (er.getMember() != null) er.getMember().removeEventRole(er);

        eventRoleRepository.delete(er);
        if (previousRole == EventRoleType.BOOTH_OWNER) {
            eventParticipationService.afterBoothOwnerRoleRemoved(eventId, targetMemberId);
        }
    }

    @Override
    public List<EventRoleDto> getRolesByEvent(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
        return eventRoleRepository.findByEventIdWithMember(eventId).stream()
                .map(
                        r ->
                                new EventRoleDto(
                                        r.getMember().getId(),
                                        eventId,
                                        r.getRole(),
                                        r.getMember().getName()))
                .collect(Collectors.toList());
    }

    @Override
    public List<EventRoleDto> getMyRolesForEvent(Long memberId, Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository
                .findById(id)
                .map(
                        r ->
                                List.of(
                                        new EventRoleDto(
                                                memberId, eventId, r.getRole(), null)))
                .orElse(List.of());
    }

    @Override
    public List<EventRoleDto> getRolesByMember(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        return member.getEventRoles().stream()
                .map(
                        r ->
                                new EventRoleDto(
                                        memberId, r.getEvent().getId(), r.getRole(), member.getName()))
                .collect(Collectors.toList());
    }

    @Override
    public EventMemberLookupDto lookupMemberForRoleManagement(Long eventId, Long targetMemberId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        return new EventMemberLookupDto(target.getId(), target.getName());
    }

    @Override
    public boolean hasOrganizerRole(Long memberId, Long eventId) {
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository.findById(id)
                .map(er -> er.getRole() == EventRoleType.ORGANIZER)
                .orElse(false);
    }

    @Override
    public boolean hasStaffRole(Long memberId, Long eventId) {
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository.findById(id)
                .map(er -> er.getRole() == EventRoleType.STAFF)
                .orElse(false);
    }

    @Override
    public boolean hasBoothOwnerRole(Long memberId, Long eventId) {
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository.findById(id)
                .map(er -> er.getRole() == EventRoleType.BOOTH_OWNER)
                .orElse(false);
    }

    @Override
    public boolean hasJudgeRole(Long memberId, Long eventId) {
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository.findById(id)
                .map(er -> er.getRole() == EventRoleType.JUDGE)
                .orElse(false);
    }

    @Override
    public boolean hasAnyRole(Long memberId, Long eventId) {
        EventRoleId id = new EventRoleId(memberId, eventId);
        return eventRoleRepository.existsById(id);
    }
}
