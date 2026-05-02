package CS.back.domain.event.repository;

import CS.back.domain.event.entity.BoothSlotInviteToken;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothSlotInviteTokenRepository extends JpaRepository<BoothSlotInviteToken, Long> {

    Optional<BoothSlotInviteToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from BoothSlotInviteToken t where t.tokenHash = :tokenHash")
    Optional<BoothSlotInviteToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    List<BoothSlotInviteToken> findByEvent_IdAndSlotIdAndUsedAtIsNullAndRevokedAtIsNull(Long eventId, String slotId);

    List<BoothSlotInviteToken> findByEvent_Id(Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update BoothSlotInviteToken t set t.usedByMember = null where t.usedByMember.id = :memberId")
    int clearUsedByMember(@Param("memberId") Long memberId);
}
