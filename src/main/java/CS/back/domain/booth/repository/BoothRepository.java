package CS.back.domain.booth.repository;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothRepository extends JpaRepository<Booth, Long> {

    // eventId로 부스 목록 조회 + owner + event 같이 로딩 (중복 방지 distinct)
    @Query("""
        select distinct b
        from Booth b
        join fetch b.owner
        left join fetch b.events e
        where b.owner.id = :ownerId
    """)
    List<Booth> findAllByOwnerIdWithOwnerAndEvents(@Param("ownerId") Long ownerId);

    @Query("select b from Booth b join fetch b.owner where b.id = :id")
    Optional<Booth> findByIdWithOwner(@Param("id") Long id);

    @Query("select b from Booth b join fetch b.owner where b.owner.id = :ownerId")
    List<Booth> findAllByOwnerIdWithOwner(Long ownerId);

    @Query("select distinct b from Booth b join fetch b.owner where b.id in :ids")
    List<Booth> findAllByIdInWithOwner(@Param("ids") List<Long> ids);

    @Query("""
        select new CS.back.domain.booth.dto.BoothResponseDto(
            b.id,
            o.id,
            o.name,
            o.profileImageUrl,
            b.name,
            b.teamNumber,
            b.title,
            null,
            b.description,
            b.viewCount,
            b.cooldownViewCount,
            b.cooldownViewCountBackfilled,
            b.likesCount,
            b.visitorsCount,
            b.commentsCount,
            b.titleImage,
            null,
            null,
            b.createdAt,
            b.updatedAt,
            b.category,
            b.awardTeam,
            null,
            b.claimStatus,
            null
        )
        from Event e
        join e.booths b
        join b.owner o
        where e.id = :eventId
    """)
    List<BoothResponseDto> findBoothDtosByEventId(@Param("eventId") Long eventId);

    @Query("""
        select new CS.back.domain.booth.dto.BoothResponseDto(
            b.id,
            o.id,
            o.name,
            o.profileImageUrl,
            b.name,
            b.teamNumber,
            b.title,
            null,
            b.description,
            b.viewCount,
            b.cooldownViewCount,
            b.cooldownViewCountBackfilled,
            b.likesCount,
            b.visitorsCount,
            b.commentsCount,
            b.titleImage,
            null,
            null,
            b.createdAt,
            b.updatedAt,
            b.category,
            b.awardTeam,
            null,
            b.claimStatus,
            null
        )
        from Booth b
        join b.owner o
        where b.id in :boothIds
        order by b.id asc
    """)
    List<BoothResponseDto> findBoothDtosByBoothIds(@Param("boothIds") List<Long> boothIds);

    @Query("""
        select b.id, iu
        from Booth b
        join b.imageUrls iu
        where b.id in :boothIds
    """)
    List<Object[]> findImageUrlsByBoothIds(@Param("boothIds") List<Long> boothIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Booth b set b.visitorsCount = b.visitorsCount + 1 where b.id = :id")
    int increaseVisitorsCount(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    update Booth b
    set b.viewCount = coalesce(b.viewCount, 0) + :delta,
        b.visitorsCount = b.visitorsCount + :delta
    where b.id = :boothId
""")
    int increaseViewAndVisitorsCount(
            @Param("boothId") Long boothId,
            @Param("delta") int delta
    );

    Boolean existsByIdAndOwnerId(Long boothId, Long ownerId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Booth b
        set b.commentsCount = coalesce(b.commentsCount, 0) + :delta
        where b.id = :id
    """)
    int updateCommentsCount(@Param("id") Long id, @Param("delta") int delta);

    /** Any linked event id for analytics when the client has no event context (stable choice). */
    @Query("select min(e.id) from Booth b join b.events e where b.id = :boothId")
    Optional<Long> findFirstLinkedEventIdByBoothId(@Param("boothId") Long boothId);

    @Query("""
        select case when count(b) > 0 then true else false end
        from Booth b join b.events e
        where b.id = :boothId and e.id = :eventId
    """)
    boolean existsLinkedEvent(
            @Param("boothId") Long boothId,
            @Param("eventId") Long eventId
    );

    @Query("select e.id from Booth b join b.events e where b.id = :boothId")
    List<Long> findLinkedEventIdsByBoothId(@Param("boothId") Long boothId);

    @Query("select distinct b.id from Event e join e.booths b where e.id = :eventId")
    List<Long> findBoothIdsByEventId(@Param("eventId") Long eventId);

    @Query("""
        select new CS.back.domain.booth.dto.BoothPublicListItemDto(
            b.id,
            b.name,
            b.teamNumber,
            b.title,
            b.description,
            b.cooldownViewCount,
            b.cooldownViewCountBackfilled,
            b.likesCount,
            b.commentsCount,
            b.titleImage,
            b.category,
            b.awardTeam,
            b.claimStatus
        )
        from Booth b
        where b.id in :boothIds
        order by b.id asc
    """)
    List<BoothPublicListItemDto> findPublicListDtosByBoothIds(
            @Param("boothIds") List<Long> boothIds
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Booth b
        set b.cooldownViewCount = coalesce(b.cooldownViewCount, 0) + 1
        where b.id = :boothId
    """)
    int incrementCooldownViewCount(@Param("boothId") Long boothId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    update Booth b
    set b.cooldownViewCount = coalesce(b.cooldownViewCount, 0) + :delta
    where b.id = :boothId
""")
    int increaseCooldownViewCount(
            @Param("boothId") Long boothId,
            @Param("delta") int delta
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Booth b
        set b.viewCount = coalesce(b.viewCount, 0) + 1
        where b.id = :boothId
    """)
    int incrementViewCount(@Param("boothId") Long boothId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Booth b
        set b.cooldownViewCount = :count,
            b.cooldownViewCountBackfilled = true
        where b.id = :boothId
    """)
    int setCooldownViewCount(
            @Param("boothId") Long boothId,
            @Param("count") Long count
    );

    @Query("select b.id from Booth b order by b.id asc")
    List<Long> findAllBoothIds();

    @Query("""
        select b.id
        from Booth b
        where b.cooldownViewCountBackfilled = false
          and exists (
              select 1
              from AnalyticsLog l
              where l.boothId = b.id
                and l.actionType = :actionType
          )
        order by b.id asc
    """)
    List<Long> findBoothIdsNeedingCooldownViewSync(
            @Param("actionType") AnalyticsActionType actionType,
            Pageable pageable
    );
}