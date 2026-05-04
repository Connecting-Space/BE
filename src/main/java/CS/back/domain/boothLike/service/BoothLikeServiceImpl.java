package CS.back.domain.boothLike.service;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.service.AnalyticsLogService;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.boothLike.dto.BoothLikeResponseDto;
import CS.back.domain.boothLike.dto.BoothLikeStatusDto;
import CS.back.domain.boothLike.entity.BoothLike;
import CS.back.domain.boothLike.repository.BoothLikeRepository;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoothLikeServiceImpl implements BoothLikeService {

    private final BoothLikeRepository boothLikeRepository;
    private final BoothRepository boothRepository;
    private final MemberRepository memberRepository;
    private final AnalyticsLogService analyticsLogService;
    private final HttpServletRequest request;

    @Override
    @Transactional
    public BoothLikeResponseDto createBoothLike(Long memberId, Long boothId, Long eventId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (boothLikeRepository.existsByMemberIdAndBoothId(memberId, boothId)) {
            long likeCount = effectiveLikeCount(booth);
            return new BoothLikeResponseDto(boothId, true, likeCount);
        }

        boothLikeRepository.saveAndFlush(new BoothLike(booth, member));
        booth.increaseLikesCount();
        boothRepository.save(booth);
        final Long eventIdForAnalytics;
        if (eventId != null) {
            boolean linked = booth.getEvents().stream().anyMatch(e -> e.getId().equals(eventId));
            if (!linked) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "Booth is not linked to the given event");
            }
            eventIdForAnalytics = eventId;
        } else {
            eventIdForAnalytics = booth.getEvents().stream().findFirst().map(e -> e.getId()).orElse(null);
        }
        analyticsLogService.track(
                eventIdForAnalytics,
                boothId,
                memberId,
                analyticsLogService.resolveVisitorUuid(null, request),
                AnalyticsActionType.BOOTH_LIKE,
                null,
                request);

        long likeCount = effectiveLikeCount(booth);
        return new BoothLikeResponseDto(boothId, true, likeCount);
    }

    @Override
    @Transactional
    public BoothLikeResponseDto deleteBoothLike(Long memberId, Long boothId) {
        if (!memberRepository.existsById(memberId)) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }

        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        if (boothLikeRepository.existsByMemberIdAndBoothId(memberId, boothId)) {
            boothLikeRepository.deleteByMemberIdAndBoothId(memberId, boothId);
            booth.decreaseLikesCount();
            boothRepository.save(booth);
        }

        long likeCount = effectiveLikeCount(boothRepository.findById(boothId).orElse(booth));
        return new BoothLikeResponseDto(boothId, false, likeCount);
    }

    @Override
    @Transactional(readOnly = true)
    public BoothLikeStatusDto getStatus(Long memberId, Long boothId) {
        Booth booth = boothRepository.findById(boothId)
                .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));

        long likeCount = effectiveLikeCount(booth);
        boolean liked =
                memberId != null && boothLikeRepository.existsByMemberIdAndBoothId(memberId, boothId);
        return new BoothLikeStatusDto(liked, likeCount);
    }

    private static long effectiveLikeCount(Booth booth) {
        Integer n = booth.getLikesCount();
        return n != null ? n.longValue() : 0L;
    }
}
