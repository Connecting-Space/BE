package CS.back.domain.analytics.repository;

import CS.back.domain.analytics.entity.AnalyticsActionType;
import CS.back.domain.analytics.entity.AnalyticsLog;
import CS.back.global.util.AnalyticsDateTimeSupport;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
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
        where l.boothId in :boothIds
          and l.actionType = :actionType
        order by l.boothId asc, l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByBoothIdsAndActionTypeOrderByCreatedAt(
            @Param("boothIds") Collection<Long> boothIds,
            @Param("actionType") AnalyticsActionType actionType);

    @Query("""
        select l
        from AnalyticsLog l
        where l.boothId = :boothId
          and l.actionType = :actionType
          and l.createdAt >= :since
          and l.actorKey = :actorKey
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByBoothActorSince(
            @Param("boothId") Long boothId,
            @Param("actorKey") String actorKey,
            @Param("actionType") AnalyticsActionType actionType,
            @Param("since") java.time.LocalDateTime since);

    @Query("""
    select l
    from AnalyticsLog l
    where l.boothId = :boothId
      and l.actionType = :actionType
      and l.createdAt >= :since
      and l.actorKey in :actorKeys
    order by l.createdAt asc, l.id asc
""")
    List<AnalyticsLog> findViewLogsByBoothActorsSince(
            @Param("boothId") Long boothId,
            @Param("actorKeys") Collection<String> actorKeys,
            @Param("actionType") AnalyticsActionType actionType,
            @Param("since") LocalDateTime since
    );

    @Query("""
    select l
    from AnalyticsLog l
    where l.boothId = :boothId
      and l.actionType = :actionType
      and l.actorKey in :actorKeys
    order by l.createdAt asc, l.id asc
""")
    List<AnalyticsLog> findViewLogsByBoothActors(
            @Param("boothId") Long boothId,
            @Param("actorKeys") Collection<String> actorKeys,
            @Param("actionType") AnalyticsActionType actionType
    );

    @Query("""
        select distinct l.boothId
        from AnalyticsLog l
        where l.boothId in :boothIds
          and l.actionType = :actionType
    """)
    List<Long> findBoothIdsWithViewLogsAmong(
            @Param("boothIds") Collection<Long> boothIds,
            @Param("actionType") AnalyticsActionType actionType);

    @Query("""
        select distinct l.eventId
        from AnalyticsLog l
        where l.eventId in :eventIds
          and l.actionType in :actionTypes
    """)
    List<Long> findEventIdsWithViewLogsAmong(
            @Param("eventIds") Collection<Long> eventIds,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

    @Query("""
        select l
        from AnalyticsLog l
        where l.eventId = :eventId
          and l.actionType in :actionTypes
          and l.createdAt >= :since
          and l.actorKey = :actorKey
        order by l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByEventActorSince(
            @Param("eventId") Long eventId,
            @Param("actorKey") String actorKey,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes,
            @Param("since") LocalDateTime since);

    @Query("""
    select l
    from AnalyticsLog l
    where l.eventId = :eventId
      and l.actionType in :actionTypes
      and l.createdAt >= :since
      and l.actorKey in :actorKeys
    order by l.createdAt asc, l.id asc
""")
    List<AnalyticsLog> findViewLogsByEventActorsSince(
            @Param("eventId") Long eventId,
            @Param("actorKeys") Collection<String> actorKeys,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes,
            @Param("since") LocalDateTime since
    );

    @Query("""
    select l
    from AnalyticsLog l
    where l.eventId = :eventId
      and l.actionType in :actionTypes
      and l.actorKey in :actorKeys
    order by l.createdAt asc, l.id asc
""")
    List<AnalyticsLog> findViewLogsByEventActors(
            @Param("eventId") Long eventId,
            @Param("actorKeys") Collection<String> actorKeys,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes
    );

    @Query("""
        select l
        from AnalyticsLog l
        where l.eventId in :eventIds
          and l.actionType in :actionTypes
        order by l.eventId asc, l.createdAt asc, l.id asc
    """)
    List<AnalyticsLog> findViewLogsByEventIdsAndActionTypesOrderByCreatedAt(
            @Param("eventIds") Collection<Long> eventIds,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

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
          and (:applyMemberIds = false or l.memberId in :memberIds)
          and (:visitorUuid is null or l.visitorUuid = :visitorUuid)
          and (:actorKey is null or l.actorKey = :actorKey)
          and (:clientIp is null or lower(l.clientIp) like lower(concat('%', :clientIp, '%')))
    """)
    Page<AnalyticsLog> findAllWithFilters(
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") AnalyticsActionType actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            Pageable pageable);

    @Query("""
        select l
        from AnalyticsLog l
        where l.createdAt >= :since
          and (:eventId is null or l.eventId = :eventId)
          and (:boothId is null or l.boothId = :boothId)
          and (:actionType is null or l.actionType = :actionType)
          and (:applyMemberIds = false or l.memberId in :memberIds)
          and (:visitorUuid is null or l.visitorUuid = :visitorUuid)
          and (:actorKey is null or l.actorKey = :actorKey)
          and (:clientIp is null or lower(l.clientIp) like lower(concat('%', :clientIp, '%')))
          and l.actionType in :actionTypes
        order by l.createdAt asc, l.id asc
        """)
    List<AnalyticsLog> findLogsForAdminFiltersSince(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") AnalyticsActionType actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            @Param("actionTypes") Collection<AnalyticsActionType> actionTypes);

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

    interface AdminDayCountProjection {
        java.sql.Date getDay();

        Long getCnt();
    }

    interface AdminActionCountProjection {
        String getActionType();

        Long getCnt();
    }

    interface AdminTopEventProjection {
        Long getEventId();

        Long getCnt();
    }

    interface AdminTopBoothProjection {
        Long getBoothId();

        Long getCnt();
    }

    @Query(
            value =
                    "SELECT "
                            + AnalyticsDateTimeSupport.SQL_KST_DAY_EXPR
                            + """
             AS day, COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
              AND l.action_type IN (:actionTypes)
            """
                            + "GROUP BY "
                            + AnalyticsDateTimeSupport.SQL_KST_DAY_EXPR
                            + " ORDER BY day",
            nativeQuery = true)
    List<AdminDayCountProjection> countByDayForAdminFilters(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            @Param("actionTypes") Collection<String> actionTypes);

    @Query(
            value =
                    """
            SELECT l.action_type AS actionType, COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
            GROUP BY l.action_type
            ORDER BY cnt DESC
            """,
            nativeQuery = true)
    List<AdminActionCountProjection> countByActionTypeForAdminFilters(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp);

    @Query(
            value =
                    """
            SELECT COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
            """,
            nativeQuery = true)
    long countAllLogsForAdminFilters(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp);

    @Query(
            value =
                    """
            SELECT COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
              AND l.action_type IN (:actionTypes)
            """,
            nativeQuery = true)
    long countLogsForAdminFilters(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            @Param("actionTypes") Collection<String> actionTypes);

    @Query(
            value =
                    """
            SELECT COUNT(DISTINCT l.actor_key) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
            """,
            nativeQuery = true)
    long countDistinctActorsForAdminFilters(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp);

    @Query(
            value =
                    """
            SELECT l.event_id AS eventId, COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND l.event_id IS NOT NULL
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
              AND l.action_type IN (:actionTypes)
            GROUP BY l.event_id
            ORDER BY cnt DESC
            LIMIT :limit
            """,
            nativeQuery = true)
    List<AdminTopEventProjection> findTopEventsByViewsForAdmin(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            @Param("actionTypes") Collection<String> actionTypes,
            @Param("limit") int limit);

    @Query(
            value =
                    """
            SELECT l.booth_id AS boothId, COUNT(l.id) AS cnt
            FROM analytics_log l
            WHERE l.created_at >= :since
              AND l.booth_id IS NOT NULL
              AND (:eventId IS NULL OR l.event_id = :eventId)
              AND (:boothId IS NULL OR l.booth_id = :boothId)
              AND (:actionType IS NULL OR l.action_type = :actionType)
              AND (:applyMemberIds = false OR l.member_id IN (:memberIds))
              AND (:visitorUuid IS NULL OR l.visitor_uuid = :visitorUuid)
              AND (:actorKey IS NULL OR l.actor_key = :actorKey)
              AND (:clientIp IS NULL OR LOWER(l.client_ip) LIKE LOWER(CONCAT('%', :clientIp, '%')))
              AND l.action_type IN (:actionTypes)
            GROUP BY l.booth_id
            ORDER BY cnt DESC
            LIMIT :limit
            """,
            nativeQuery = true)
    List<AdminTopBoothProjection> findTopBoothsForAdmin(
            @Param("since") LocalDateTime since,
            @Param("eventId") Long eventId,
            @Param("boothId") Long boothId,
            @Param("actionType") String actionType,
            @Param("applyMemberIds") boolean applyMemberIds,
            @Param("memberIds") Collection<Long> memberIds,
            @Param("visitorUuid") String visitorUuid,
            @Param("actorKey") String actorKey,
            @Param("clientIp") String clientIp,
            @Param("actionTypes") Collection<String> actionTypes,
            @Param("limit") int limit);
}
