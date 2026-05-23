package CS.back.domain.event.repository;

import CS.back.domain.event.entity.BoothClaimInviteToken;
import CS.back.domain.event.entity.BoothClaimInviteType;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothClaimInviteTokenRepository extends JpaRepository<BoothClaimInviteToken, Long> {

    Optional<BoothClaimInviteToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from BoothClaimInviteToken t where t.tokenHash = :tokenHash")
    Optional<BoothClaimInviteToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    List<BoothClaimInviteToken> findByBooth_IdAndUsedAtIsNullAndRevokedAtIsNull(Long boothId);

    List<BoothClaimInviteToken> findByBooth_IdAndInviteTypeAndUsedAtIsNullAndRevokedAtIsNull(
            Long boothId, BoothClaimInviteType inviteType);
}

