package CS.back.domain.like.service;

import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.like.entity.AnonymousLike;
import CS.back.domain.like.repository.AnonymousLikeRepository;
import CS.back.global.entity.TargetType;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AnonymousLikeService {

    private final AnonymousLikeRepository anonymousLikeRepository;
    private final BoothRepository boothRepository;
    private final EventRepository eventRepository;

    /**
     * 익명 좋아요 추가
     */
    @Transactional
    public boolean like(TargetType type, Long targetId, String visitorId) {
        if (visitorId == null || visitorId.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "visitorId is required");
        }

        Optional<AnonymousLike> existing =
                anonymousLikeRepository.findByTargetTypeAndTargetIdAndVisitorId(type, targetId, visitorId);

        if (existing.isPresent()) return false;

        // 좋아요 저장
        AnonymousLike like = new AnonymousLike(type, targetId, visitorId);
        anonymousLikeRepository.save(like);

        if (type == TargetType.BOOTH) {
            Booth booth = boothRepository.findById(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found"));
            booth.increaseLikesCount();
            boothRepository.save(booth);
        }

        if (type == TargetType.EVENT) {
            Event event = eventRepository.findById(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found"));
            event.increaseLikesCount();
            eventRepository.save(event);
        }

        return true;
    }

    /**
     * 익명 좋아요 취소
     */
    @Transactional
    public boolean unlike(TargetType type, Long targetId, String visitorId) {
        if (visitorId == null || visitorId.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "visitorId is required");
        }

        Optional<AnonymousLike> existing =
                anonymousLikeRepository.findByTargetTypeAndTargetIdAndVisitorId(type, targetId, visitorId);

        if (existing.isEmpty()) return false;

        // 좋아요 삭제
        anonymousLikeRepository.delete(existing.get());

        if (type == TargetType.BOOTH) {
            Booth booth = boothRepository.findById(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.BOOTH_NOT_FOUND, "Booth not found"));
            booth.decreaseLikesCount();
            boothRepository.save(booth);
        }

        if (type == TargetType.EVENT) {
            Event event = eventRepository.findById(targetId)
                    .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found"));
            event.decreaseLikesCount();
            eventRepository.save(event);
        }

        return true;
    }

    /**
     * 좋아요 개수 조회
     */
    @Transactional(readOnly = true)
    public long countLikes(TargetType type, Long targetId) {
        return anonymousLikeRepository.countByTargetTypeAndTargetId(type, targetId);
    }

    /**
     * 특정 유저가 좋아요 눌렀는지 조회
     */
    @Transactional(readOnly = true)
    public boolean hasLiked(TargetType type, Long targetId, String visitorId) {
        if (visitorId == null || visitorId.isBlank()) return false;
        return anonymousLikeRepository
                .findByTargetTypeAndTargetIdAndVisitorId(type, targetId, visitorId)
                .isPresent();
    }
}


