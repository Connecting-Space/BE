package CS.back.domain.boothRating;

import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.qr.EventBoothLinks;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BoothRatingService {
    private final BoothRatingRepository ratings;
    private final BoothRepository booths;
    private final MemberRepository members;
    private final EventRepository events;
    private final EventBoothLinks boothLinks;

    @Transactional(readOnly = true)
    public List<RatingDto> list(Long boothId) {
        if (booths.findById(boothId).filter(b -> !b.isDeleted()).isEmpty()) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND);
        }
        return ratings.findVisibleByBoothId(boothId)
                .stream().map(RatingDto::from).toList();
    }

    @Transactional
    public RatingDto create(Long memberId, Long boothId, RatingRequest input) {
        if (memberId == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        if (input == null || input.eventId() == null || input.eventId() <= 0
                || input.score() == null || input.score() < 1 || input.score() > 5
                || (input.comment() != null && input.comment().length() > 1000)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "행사를 선택하고 별점 1~5점과 1,000자 이내의 평가를 입력해 주세요.");
        }
        var event = events.findById(input.eventId()).filter(EventBoothLinks::isPublicEvent)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        var booth = booths.findById(boothId).orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND));
        if (!boothLinks.hasActiveBooth(event, boothId)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "행사에 연결되지 않은 부스입니다.");
        }
        var member = members.findById(memberId).filter(m -> !m.isDeleted())
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        if (ratings.existsByBoothIdAndMemberId(boothId, memberId)) {
            throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "이미 평가한 부스입니다.");
        }
        BoothRating saved;
        try {
            saved = ratings.saveAndFlush(new BoothRating(booth, member, input));
        } catch (DataIntegrityViolationException ex) {
            // A concurrent request can win the unique index after the existence check.
            if (ex.getCause() instanceof ConstraintViolationException constraint
                    && constraint.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
                throw new ApiException(ErrorCode.DUPLICATE_RESOURCE, "이미 평가한 부스입니다.");
            }
            throw ex;
        }
        return RatingDto.from(saved);
    }
}
