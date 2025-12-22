package CS.back.domain.rating.repository;

import CS.back.domain.rating.entity.AnonymousRating;
import CS.back.global.entity.TargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface AnonymousRatingRepository extends JpaRepository<AnonymousRating, Long> {
    Optional<AnonymousRating> findByTargetTypeAndTargetIdAndVisitorId(TargetType targetType, Long targetId, String visitorId);
    List<AnonymousRating> findByTargetTypeAndTargetId(TargetType targetType, Long targetId);
}

