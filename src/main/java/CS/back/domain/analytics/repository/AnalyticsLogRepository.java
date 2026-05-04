package CS.back.domain.analytics.repository;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import java.util.Collection;
import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnalyticsLogRepository extends JpaRepository<AnalyticsLog, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AnalyticsLog l where l.createdAt < :cutoff")
    int deleteAllOlderThan(@Param("cutoff") LocalDateTime cutoff);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update AnalyticsLog l
        set l.memberId = :memberId,
            l.actorKey = :memberActorKey
        where l.memberId is null
          and l.visitorUuid = :visitorUuid
    """)
    int mergeVisitorLogsToMember(
            @Param("memberId") Long memberId,
            @Param("memberActorKey") String memberActorKey,
            @Param("visitorUuid") String visitorUuid);

    @Query("""
        select l
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.actionType in :actionTypes
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByEventAndActionTypesOrderByCreatedAt(
            @Param("eventId") Long eventId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.actionType in :actionTypes
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findLogsByEventAndActionTypesOrderByCreatedAt(
            @Param("eventId") Long eventId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType = :actionType
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByBoothAndActionTypeOrderByCreatedAt(
            @Param("boothId") Long boothId, @Param("actionType") AnalyticsActionType actionType);

    @Query("""
        select l
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType in :actionTypes
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findLogsByBoothAndActionTypesOrderByCreatedAt(
            @Param("boothId") Long boothId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l
        from AnalyticsLog l
        where (:eventId is null or l.eventId = :eventId)
          and (:boothId is null or l.boothId = :boothId)
          and (:actionType is null or l.actionType = :actionType)
          and (:memberId is null or l.memberId = :memberId)
          and (:visitorUuid is null or l.visitorUuid = :visitorUuid)
          and (:actorKey is null or l.actorKey = :actorKey)
    """)
    Page<AnalyticsLog> findAllWithFilters(
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") AnalyticsActionType actionType,
            @Param("memberId") Long memberId,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            Pageable pageable);

    @Query("""
        select count(distinct l.actorKey)
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.actionType in :actionTypes
    """)
    long countDistinctActorsByEventAndActionTypes(
            @Param("eventId") Long eventId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select count(l.id)
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.actionType in :actionTypes
    """)
    long countByEventAndActionTypes(
            @Param("eventId") Long eventId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l.boothId as boothId, count(l.id) as value
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.boothId is not null
          and l.actionType in :actionTypes
        group by l.boothId
        order by count(l.id) desc
    """)
    List<BoothMetricProjection> findTopBoothsByEventAndActionTypes(
            @Param("eventId") Long eventId,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes,
            Pageable pageable);

    @Query("""
        select b.category as category, count(l.id) as value
        from AnalyticsLog l
        join Booth b on b.id = l.boothId
        where l.eventId = :eventId
          and l.boothId is not null
          and l.actionType in :actionTypes
          and b.category is not null
          and b.category <> ''
        group by b.category
        order by count(l.id) desc
    """)
    List<CategoryMetricProjection> findTopCategoriesByEventAndActionTypes(
            @Param("eventId") Long eventId,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes,
            Pageable pageable);

    @Query("""
        select count(distinct l.actorKey)
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType = :actionType
    """)
    long countDistinctActorsByBoothAndActionType(
            @Param("boothId") Long boothId, @Param("actionType") AnalyticsActionType actionType);

    @Query("""
        select count(distinct l.actorKey)
        from AnalyticsLog l
        where l.actionType = :actionType
          and l.targetKey = :targetKey
    """)
    long countDistinctActorsByActionTypeAndTargetKey(
            @Param("actionType") AnalyticsActionType actionType,
            @Param("targetKey") String targetKey);

    @Query("""
        select count(l.id)
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType in :actionTypes
    """)
    long countByBoothAndActionTypes(
            @Param("boothId") Long boothId, @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l.targetKey as targetKey, count(l.id) as value
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType = :actionType
          and l.targetKey is not null
          and l.targetKey <> ''
        group by l.targetKey
        order by count(l.id) desc
    """)
    List<LinkMetricProjection> findLinkMetricsByBoothAndActionType(
            @Param("boothId") Long boothId, @Param("actionType") AnalyticsActionType actionType);

    interface BoothMetricProjection {
        Long getBoothId();
        Long getValue();
    }

    interface CategoryMetricProjection {
        String getCategory();
        Long getValue();
    }

    interface LinkMetricProjection {
        String getTargetKey();
        Long getValue();
    }

    @Query("""
            select l.eventId as eventId, count(l.id) as cnt
            from AnalyticsLog l
            where l.boothId = :boothId
              and l.actionType = :actionType
            group by l.eventId
            """)
    List<EventActionCountProjection> countByBoothIdAndActionTypeGroupByEventId(
            @Param("boothId") Long boothId, @Param("actionType") AnalyticsActionType actionType);

    interface EventActionCountProjection {
        Long getEventId();

        Long getCnt();
    }
}
