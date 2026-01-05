package CS.back.domain.rating.service;

import CS.back.domain.rating.dto.AnonymousRatingRequestDto;
import CS.back.domain.rating.entity.AnonymousRating;
import CS.back.domain.rating.repository.AnonymousRatingRepository;
import CS.back.global.entity.TargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AnonymousRatingService {

    private final AnonymousRatingRepository anonymousRatingRepository;

    @Transactional
    public AnonymousRating upsertRating(AnonymousRatingRequestDto dto, String visitorId) {
        TargetType type = TargetType.valueOf(dto.getTargetType().toUpperCase());
        if (visitorId == null || visitorId.isBlank()) throw new IllegalArgumentException("visitorId required");
        if (dto.getScore() == null || dto.getScore() < 1 || dto.getScore() > 5) throw new IllegalArgumentException("score must be 1..5");

        Optional<AnonymousRating> existing = anonymousRatingRepository.findByTargetTypeAndTargetIdAndVisitorId(type, dto.getTargetId(), visitorId);
        if (existing.isPresent()) {
            AnonymousRating r = existing.get();
            r.setScore(dto.getScore());
            r.setUpdatedAt(Instant.now());
            return anonymousRatingRepository.save(r);
        } else {
            AnonymousRating r = new AnonymousRating(type, dto.getTargetId(), visitorId, dto.getScore());
            return anonymousRatingRepository.save(r);
        }
    }

    @Transactional
    public void deleteRating(String targetType, Long targetId, String visitorId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());
        if (visitorId == null || visitorId.isBlank()) throw new IllegalArgumentException("visitorId required");

        Optional<AnonymousRating> existing = anonymousRatingRepository.findByTargetTypeAndTargetIdAndVisitorId(type, targetId, visitorId);
        existing.ifPresent(r -> anonymousRatingRepository.delete(r));
    }

    @Transactional(readOnly = true)
    public double getAverageScore(String targetType, Long targetId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());
        List<AnonymousRating> list = anonymousRatingRepository.findByTargetTypeAndTargetId(type, targetId);
        if (list.isEmpty()) return 0.0;
        return list.stream().mapToInt(AnonymousRating::getScore).average().orElse(0.0);
    }

    @Transactional(readOnly = true)
    public Optional<AnonymousRating> findByVisitor(String targetType, Long targetId, String visitorId) {
        TargetType type = TargetType.valueOf(targetType.toUpperCase());
        return anonymousRatingRepository.findByTargetTypeAndTargetIdAndVisitorId(type, targetId, visitorId);
    }
}
