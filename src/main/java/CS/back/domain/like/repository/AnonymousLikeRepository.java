package CS.back.domain.like.repository;

import CS.back.domain.like.entity.AnonymousLike;
import CS.back.global.entity.TargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AnonymousLikeRepository extends JpaRepository<AnonymousLike, Long> {
    Optional<AnonymousLike> findByTargetTypeAndTargetIdAndVisitorId(TargetType targetType, Long targetId, String visitorId);
    long countByTargetTypeAndTargetId(TargetType targetType, Long targetId);
}

