package CS.back.domain.event.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.entity.BoothOwnerMember;
import CS.back.domain.booth.entity.BoothOwnerRoleType;
import CS.back.domain.booth.repository.BoothOwnerMemberRepository;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.dto.BoothCoOwnerInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteMintRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteMintResponseDto;
import CS.back.domain.event.dto.BoothCoOwnerInvitePreviewDto;
import CS.back.domain.event.entity.BoothClaimInviteToken;
import CS.back.domain.event.entity.BoothClaimInviteType;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.BoothClaimInviteTokenRepository;
import CS.back.domain.event.util.BoothSlotInviteTokenHasher;
import CS.back.domain.member.entity.Member;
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
public class BoothCoOwnerInviteServiceImpl implements BoothCoOwnerInviteService {
    private static final int DEFAULT_EXPIRES_HOURS = 168;
    private static final List<Integer> ALLOWED_EXPIRES_HOURS = List.of(1, 24, 72, 168);

    private final BoothClaimInviteTokenRepository boothClaimInviteTokenRepository;
    private final BoothRepository boothRepository;
    private final MemberRepository memberRepository;
    private final BoothOwnerMemberRepository boothOwnerMemberRepository;
    private final AnalyticsLogService analyticsLogService;

    @Override
    @Transactional
    public BoothCoOwnerInviteMintResponseDto mint(Long requesterMemberId, Long boothId, BoothCoOwnerInviteMintRequestDto body) {
        Booth booth = boothRepository.findById(boothId).orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        if (!isPrimaryOwner(requesterMemberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Primary Owner만 Co-Owner 초대 링크를 발급할 수 있습니다.");
        }

        List<BoothClaimInviteToken> active =
                boothClaimInviteTokenRepository.findByBooth_IdAndInviteTypeAndUsedAtIsNullAndRevokedAtIsNull(
                        boothId, BoothClaimInviteType.CO_OWNER_INVITE);
        LocalDateTime now = LocalDateTime.now();
        for (BoothClaimInviteToken t : active) {
            t.setRevokedAt(now);
        }
        boothClaimInviteTokenRepository.saveAll(active);

        int expiresHours = resolveExpiresHours(body != null ? body.getExpiresInHours() : null);
        String raw = BoothSlotInviteTokenHasher.newRawToken();
        String hash = BoothSlotInviteTokenHasher.sha256Hex(raw);
        Event linkedEvent = booth.getEvents() != null && !booth.getEvents().isEmpty()
                ? booth.getEvents().iterator().next()
                : null;
        if (linkedEvent == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이벤트에 연결된 부스에서만 Co-Owner 초대 링크를 발급할 수 있습니다.");
        }

        BoothClaimInviteToken token = new BoothClaimInviteToken();
        token.setBooth(booth);
        token.setEvent(linkedEvent);
        token.setTokenHash(hash);
        token.setInviteType(BoothClaimInviteType.CO_OWNER_INVITE);
        token.setExpiresAt(now.plusHours(expiresHours));
        boothClaimInviteTokenRepository.save(token);
        return new BoothCoOwnerInviteMintResponseDto(raw);
    }

    @Override
    @Transactional
    public void revoke(Long requesterMemberId, Long boothId, String rawToken) {
        Booth booth = boothRepository.findById(boothId).orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        if (!isPrimaryOwner(requesterMemberId, booth)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Primary Owner만 Co-Owner 초대 링크를 철회할 수 있습니다.");
        }
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothClaimInviteToken token =
                boothClaimInviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);
        if (token.getBooth() == null || !boothId.equals(token.getBooth().getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "해당 부스의 초대 링크만 철회할 수 있습니다.");
        }
        if (token.getInviteType() != BoothClaimInviteType.CO_OWNER_INVITE) {
            throw invalidInvite();
        }
        if (token.getUsedAt() != null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 사용된 초대 링크는 철회할 수 없습니다.");
        }
        if (token.getRevokedAt() != null) {
            return;
        }
        token.setRevokedAt(LocalDateTime.now());
        boothClaimInviteTokenRepository.save(token);
    }

    @Override
    public BoothCoOwnerInvitePreviewDto preview(String rawToken) {
        String hash = BoothSlotInviteTokenHasher.sha256Hex(rawToken);
        BoothClaimInviteToken token = boothClaimInviteTokenRepository.findByTokenHash(hash).orElseThrow(this::invalidInvite);
        if (!isTokenUsable(token) || token.getInviteType() != BoothClaimInviteType.CO_OWNER_INVITE) {
            throw invalidInvite();
        }
        Booth booth = token.getBooth();
        if (booth == null) {
            throw invalidInvite();
        }
        String ownerName = booth.getOwner() != null ? booth.getOwner().getName() : null;
        return new BoothCoOwnerInvitePreviewDto(booth.getId(), booth.getName(), booth.getTitle(), ownerName);
    }

    @Override
    @Transactional
    public BoothOwnerMemberDto claim(Long memberId, BoothCoOwnerInviteClaimRequestDto body, HttpServletRequest request) {
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        String hash = BoothSlotInviteTokenHasher.sha256Hex(body.getToken());
        BoothClaimInviteToken token =
                boothClaimInviteTokenRepository.findByTokenHashForUpdate(hash).orElseThrow(this::invalidInvite);
        if (!isTokenUsable(token) || token.getInviteType() != BoothClaimInviteType.CO_OWNER_INVITE) {
            throw invalidInvite();
        }
        Booth booth = token.getBooth();
        if (booth == null) {
            throw invalidInvite();
        }
        if (isPrimaryOwner(memberId, booth)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 해당 부스의 Primary Owner입니다.");
        }
        if (boothOwnerMemberRepository.existsByBooth_IdAndMember_Id(booth.getId(), memberId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이미 Co-Owner로 등록되어 있습니다.");
        }

        BoothOwnerMember row = new BoothOwnerMember();
        row.setBooth(booth);
        row.setMember(member);
        row.setRoleType(BoothOwnerRoleType.CO_OWNER);
        boothOwnerMemberRepository.save(row);

        token.setUsedAt(LocalDateTime.now());
        token.setUsedByMember(member);
        boothClaimInviteTokenRepository.save(token);

        Long eventIdForLog = token.getEvent() != null ? token.getEvent().getId() : null;

        analyticsLogService.trackMemberAction(
                memberId,
                AnalyticsActionType.BOOTH_CO_OWNER_ADDED,
                eventIdForLog,
                booth.getId(),
                BoothClaimInviteType.CO_OWNER_INVITE.name(),
                request);

        return BoothOwnerMemberDto.builder()
                .memberId(member.getId())
                .name(member.getName())
                .profileImageUrl(member.getProfileImageUrl())
                .build();
    }

    private ApiException invalidInvite() {
        return new ApiException(ErrorCode.BAD_REQUEST, "유효하지 않거나 만료된 Co-Owner 초대 링크입니다.");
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

    private boolean isPrimaryOwner(Long memberId, Booth booth) {
        return booth.getOwner() != null && booth.getOwner().getId() != null && booth.getOwner().getId().equals(memberId);
    }
}

