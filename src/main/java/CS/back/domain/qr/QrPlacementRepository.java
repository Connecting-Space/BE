package CS.back.domain.qr;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface QrPlacementRepository extends JpaRepository<QrPlacement, String> {
    Optional<QrPlacement> findByCodeAndEventId(String code, Long eventId);
    List<QrPlacement> findByEventIdOrderByLabel(Long eventId);
}
