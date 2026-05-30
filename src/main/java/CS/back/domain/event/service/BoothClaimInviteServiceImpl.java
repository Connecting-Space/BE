package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.entity.BoothClaimStatus;
import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.mapper.BoothMapper;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.dto.BoothClaimInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothClaimInviteMintRequestDto;
import CS.back.domain.event.dto.BoothClaimInviteMintResponseDto;
import CS.back.domain.event.dto.BoothClaimInvitePreviewDto;
import CS.back.domain.event.entity.BoothClaimInviteToken;
import CS.back.domain.event.entity.BoothClaimInviteType;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.BoothClaimInviteTokenRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.util.BoothSlotInviteTokenHasher;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.Role;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoothClaimInviteServiceImpl implements BoothClaimInviteService {
    private static final int DEFAULT_EXPIRES_HOURS = 168;
    private static final List<Integer> ALLOWED_EXPIRES_HOURS = List.of(1, 24, 72, 168);

    private final BoothClaimInviteTokenRepository boothClaimInviteTokenRepository;
    private final EventRepository eventRepository;
    private final BoothRepository boothRepository;
    private final MemberRepository memberRepository;
    private final EventRoleService eventRoleService;
    private final BoothOwnerMemberRepository boothOwnerMemberRepository;
    private final AnalyticsLogService analyticsLogService;

    @Override
    @Transactional
    public BoothClaimInviteMintResponseDto mint(Long operatorMemberId, Long eventId, BoothClaimInviteMintRequestDto body) {
        Member operator = memberRepository
                .findById(operatorMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = operator.getRole() == Role.ADMIN;
        if (!isAdmin && !eventRoleService.hasOrganizerRole(operatorMemberId, eventId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "클레임 링크는 주최자만 발급할 수 있습니다.");
        }

        Event event = eventRepository.findById(eventId).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        Booth booth = boothRepository.findById(body.getBoothId()).orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        boolean linked = booth.getEvents().stream().anyMatch(e -> e.getId().equals(eventId));
        if (!linked) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "해당 이벤트에 연결된 부스만 클레임 링크를 발급할 수 있습니다.");
        }

        List<BoothClaimInviteToken> active =
                boothClaimInviteTokenRepository.findByBooth_IdAndInviteTypeAndUsedAtIsNullAndRevokedAtIsNull(
                        booth.getId(), BoothClaimInviteType.PRIMARY_OWNER_CLAIM);
        LocalDateTime now = LocalDateTime.now();
        for (BoothClaimInviteToken t : active) {
            t.setRevokedAt(now);
        }
        boothClaimInviteTokenRepository.saveAll(active);

        int expiresHours = resolveExpiresHours(body.getExpiresInHours());
        String raw = BoothSlotInviteTokenHasher.newRawToken();
        String hash = BoothSlotInviteTokenHasher.sha256Hex(raw);

        BoothClaimInviteToken token = new BoothClaimInviteToken();
        token.setEvent(event);
        token.setBooth(booth);
        token.setTokenHash(hash);
        token.setInviteType(BoothClaimInviteType.PRIMARY_OWNER_CLAIM);
        token.setExpiresAt(now.plusHours(expiresHours));
        boothClaimInviteTokenRepository.save(token);
        return new BoothClaimInviteMintResponseDto(raw);
    }

    @Override
    @Transactional
    public void revoke(Long operatorMemberId, Long eventId, String rawToken) {
        Member operator = memberRepository
                .findById(operatorMemberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        boolean isAdmin = operator.getRole() == Role.ADMIN;
        if (!isAdmin && !eventRoleService.hasOrganizerRole(operatorMemberId, eventId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "클레임 링크는 주최자만 철회할 수 있습니다.");
        }
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothClaimInviteToken token =
                boothClaimInviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);
        if (token.getEvent() == null || !eventId.equals(token.getEvent().getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "해당 이벤트의 클레임 링크만 철회할 수 있습니다.");
        }
        if (token.getUsedAt() != null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 사용된 클레임 링크는 철회할 수 없습니다.");
        }
        if (token.getRevokedAt() != null) {
            return;
        }
        token.setRevokedAt(LocalDateTime.now());
        boothClaimInviteTokenRepository.save(token);
    }

    @Override
    public BoothClaimInvitePreviewDto preview(String rawToken) {
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothClaimInviteToken token = boothClaimInviteTokenRepository.findByTokenHash(hash).orElseThrow(this::invalidInvite);
        if (!isTokenUsable(token)) {
            throw invalidInvite();
        }
        if (token.getInviteType() != null && token.getInviteType() != BoothClaimInviteType.PRIMARY_OWNER_CLAIM) {
            throw invalidInvite();
        }
        Booth booth = token.getBooth();
        Event event = token.getEvent();
        if (booth == null || event == null) {
            throw invalidInvite();
        }
        String ownerName = booth.getOwner() != null ? booth.getOwner().getName() : null;
        return new BoothClaimInvitePreviewDto(
                event.getId(), event.getTitle(), booth.getId(), booth.getName(), booth.getTitle(), ownerName);
    }

    @Override
    @Transactional
    public BoothResponseDto claim(Long memberId, BoothClaimInviteClaimRequestDto body, HttpServletRequest request) {
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        String hash = BoothSlotInviteTokenHasher.sha256Hex(body.getToken());
        BoothClaimInviteToken token =
                boothClaimInviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);
        if (!isTokenUsable(token)) {
            throw invalidInvite();
        }
        if (token.getInviteType() != null && token.getInviteType() != BoothClaimInviteType.PRIMARY_OWNER_CLAIM) {
            throw invalidInvite();
        }
        Booth booth = token.getBooth();
        if (booth == null) {
            throw invalidInvite();
        }
        if (booth.getOwner() != null && booth.getOwner().getId().equals(memberId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 해당 부스의 Primary Owner입니다.");
        }

        booth.setOwner(member);
        booth.setClaimStatus(BoothClaimStatus.CLAIMED);
        boothRepository.save(booth);
        BoothResponseDto responseDto = BoothMapper.toResponseDto(booth);
        boothOwnerMemberRepository.deleteByBoothIdAndMemberId(booth.getId(), memberId);

        Event event = token.getEvent();
        if (event != null) {
            try {
                eventRoleService.assignRole(memberId, event.getId(), memberId, "BOOTH_OWNER");
            } catch (ApiException ignore) {
                // 이미 역할이 있는 경우는 무시
            }
        }

        token.setUsedAt(LocalDateTime.now());
        token.setUsedByMember(member);
        boothClaimInviteTokenRepository.save(token);

        Long eventIdForLog = event != null ? event.getId() : null;
        analyticsLogService.trackMemberAction(
                memberId,
                AnalyticsActionType.BOOTH_CLAIM,
                eventIdForLog,
                booth.getId(),
                BoothClaimInviteType.PRIMARY_OWNER_CLAIM.name(),
                request);

        return responseDto;
    }

    private ApiException invalidInvite() {
        return new ApiException(ErrorCode.BAD_REQUEST, "유효하지 않거나 만료된 클레임 링크입니다.");
    }

    private boolean isTokenUsable(BoothClaimInviteToken token) {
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

