package CS.back.domain.map.repository;

import CS.back.domain.map.entity.MapLayout;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MapLayoutRepository extends JpaRepository<MapLayout, Long> {
    Optional<MapLayout> findByEventId(Long eventId);
}

