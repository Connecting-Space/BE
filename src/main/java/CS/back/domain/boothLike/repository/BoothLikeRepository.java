package CS.back.domain.boothLike.repository;

import CS.back.domain.boothLike.entity.BoothLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothLikeRepository extends JpaRepository<BoothLike, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothLike bl where bl.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    boolean existsByMemberIdAndBoothId(Long memberId, Long boothId);

    long countByBoothId(Long boothId);

    void deleteByMemberIdAndBoothId(Long memberId, Long boothId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothLike bl where bl.booth.id = :boothId")
    void deleteByBooth_Id(@Param("boothId") Long boothId);
}
