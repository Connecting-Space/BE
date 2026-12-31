package CS.back.domain.qr;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface QrActionRepository extends JpaRepository<QrAction, Long> {
    boolean existsByVisitAndBoothIdAndType(QrVisit visit, Long boothId, QrActionType type);

    interface Reach {
        String getCode();
        long getViewers();
        long getEngaged();
    }

    interface Activity {
        String getCode();
        Long getBoothId();
        String getTitle();
        QrActionType getActionType();
        long getActions();
        long getVisitors();
        Double getAverageScore();
    }

    // Only persisted visitor ratings are attributed. Existing like and comment
    // endpoints do not provide QR context and are intentionally out of scope.
    String FEEDBACK_JOINS = """
            left join BoothRating r on a.type = RATING and r.id = a.sourceId
                and r.booth.id = a.boothId and r.eventId = :eventId and r.deletedAt is null
            """;

    String SOURCES = " from QrAction a join a.visit v " + FEEDBACK_JOINS;
    String LIVE_ACTION = """
            (a.type in (BOOTH_VIEW, EXTERNAL_LINK_CLICK, SHARE)
             or r.id is not null)
            """;
    String WINDOW = """
            where v.placement.event.id = :eventId and v.visitedAt >= :start and v.visitedAt < :end
              and
            """ + LIVE_ACTION;

    interface SourceAudience {
        String getChannel();
        long getScans();
        long getVisitors();
        long getViewers();
        long getEngaged();
    }

    // Deduplicate across every booth in a source. Keep visits without actions, including
    // unidentified scans, and only count still-live ratings as feedback.
    @Query("""
            select case when p.bookletBoothId is not null then 'BOOKLET'
                        when p.boothId is not null then 'BOOTH' else 'LOCATION' end as channel,
                   count(distinct v.id) as scans, count(distinct v.visitorKey) as visitors,
                   count(distinct case when a.type = BOOTH_VIEW then v.visitorKey end) as viewers,
                   count(distinct case when a.type <> BOOTH_VIEW and
            """ + LIVE_ACTION + """
                        then v.visitorKey end) as engaged
            from QrVisit v join v.placement p left join QrAction a on a.visit = v
            """ + FEEDBACK_JOINS + """
            where p.event.id = :eventId and v.visitedAt >= :start and v.visitedAt < :end
            group by channel
            """)
    List<SourceAudience> sourceAudience(Long eventId, LocalDateTime start, LocalDateTime end);

    @Query("""
            select v.placement.code as code,
                count(distinct case when a.type = BOOTH_VIEW then v.visitorKey end) as viewers,
                count(distinct case when a.type <> BOOTH_VIEW then v.visitorKey end) as engaged
            """ + SOURCES + WINDOW + " group by v.placement.code")
    List<Reach> reach(Long eventId, LocalDateTime start, LocalDateTime end);

    @Query("""
            select v.placement.code as code, a.boothId as boothId, b.title as title,
                a.type as actionType, count(a) as actions, count(distinct v.visitorKey) as visitors,
                avg(r.score) as averageScore
            """ + SOURCES + " left join Booth b on b.id = a.boothId " + WINDOW + " group by v.placement.code, a.boothId, b.title, a.type order by a.boothId, a.type")
    List<Activity> activity(Long eventId, LocalDateTime start, LocalDateTime end);

    interface Route {
        String getCode();
        String getSteps();
        int getOverflow();
        long getVisits();
    }

    // Group in the database. Only a short ordered list of numeric IDs per distinct
    // route crosses the DB boundary, never the individual visitor or visit keys.
    @Query(value = """
            with booth_views as (
                select p.code, a.visit_id, a.id, a.acted_at, a.booth_id,
                    lag(a.booth_id) over (partition by a.visit_id order by a.acted_at, a.id) as previous_booth
                from qr_placement p join qr_visit v on v.placement_code = p.code
                join qr_action a on a.visit_id = v.id
                where p.event_id = :eventId and v.visitor_key is not null
                  and v.visited_at >= :start and v.visited_at < :end and a.action_type = 'BOOTH_VIEW'
            ), stops as (
                select code, visit_id, booth_id,
                    row_number() over (partition by visit_id order by acted_at, id) as step_no
                from booth_views
                where previous_booth is null or previous_booth <> booth_id
            ), routes as (
                select code, visit_id,
                    group_concat(case when step_no <= :maxSteps then booth_id end order by step_no) as steps,
                    max(case when step_no > :maxSteps then 1 else 0 end) as overflow
                from stops group by code, visit_id
            )
            select code, steps, overflow, count(*) as visits
            from routes
            group by code, steps, overflow
            order by code, visits desc, steps, overflow
            """, nativeQuery = true)
    Stream<Route> routes(Long eventId, LocalDateTime start, LocalDateTime end, int maxSteps);
}
