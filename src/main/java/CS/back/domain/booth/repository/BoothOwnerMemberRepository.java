package CS.back.domain.booth.repository;

import CS.back.domain.booth.entity.BoothOwnerMember;
import CS.back.domain.booth.entity.BoothOwnerRoleType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothOwnerMemberRepository extends JpaRepository<BoothOwnerMember, Long> {

    List<BoothOwnerMember> findByBooth_IdAndRoleType(Long boothId, BoothOwnerRoleType roleType);

    Optional<BoothOwnerMember> findByBooth_IdAndMember_Id(Long boothId, Long memberId);

    boolean existsByBooth_IdAndMember_Id(Long boothId, Long memberId);

    @Query(
            """
            select count(bom.id) > 0
            from BoothOwnerMember bom
            where bom.booth.id = :boothId
              and bom.member.id = :memberId
              and bom.roleType = :roleType
            """)
    boolean existsByBoothMemberAndRole(
            @Param("boothId") Long boothId, @Param("memberId") Long memberId, @Param("roleType") BoothOwnerRoleType roleType);

    @Query(
            """
            select distinct bom.booth.id
            from BoothOwnerMember bom
            where bom.member.id = :memberId
            """)
    List<Long> findBoothIdsByMemberId(@Param("memberId") Long memberId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothOwnerMember bom where bom.booth.id = :boothId and bom.member.id = :memberId")
    int deleteByBoothIdAndMemberId(@Param("boothId") Long boothId, @Param("memberId") Long memberId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothOwnerMember bom where bom.booth.id = :boothId")
    int deleteAllByBoothId(@Param("boothId") Long boothId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoothOwnerMember bom where bom.member.id = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);
}

