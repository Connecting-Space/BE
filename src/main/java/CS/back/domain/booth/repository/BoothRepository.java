package CS.back.domain.booth.repository;

import CS.back.domain.booth.entity.Booth;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoothRepository extends JpaRepository<Booth, Long> {

    Optional<List<Booth>> findByEventId(Long eventId);
}
