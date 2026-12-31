package CS.back.domain.qr;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface QrBoothTrafficRepository extends Repository<QrVisit, Long> {
    // -1 represents the complete range. Actual hours are UTC and become KST in the service.
    int WHOLE_PERIOD = -1;

    interface Scans {
        int getUtcHour();
        Long getBoothId();
        long getScans();
        long getVisitors();
    }

    // Include unused booth QRs in the whole period, but return sparse hourly rows.
    @Query("""
            select -1 as utcHour, p.boothId as boothId, count(v.id) as scans, count(distinct v.visitorKey) as visitors
            from QrPlacement p left join QrVisit v on v.placement = p
                and v.visitedAt >= :start and v.visitedAt < :end
            where p.event.id = :eventId and p.boothId is not null
            group by p.boothId
            union all
            select hour(v.visitedAt), p.boothId, count(v.id), count(distinct v.visitorKey)
            from QrVisit v join v.placement p
            where p.event.id = :eventId and p.boothId is not null
              and v.visitedAt >= :start and v.visitedAt < :end
            group by hour(v.visitedAt), p.boothId
            """)
    List<Scans> scans(Long eventId, LocalDateTime start, LocalDateTime end);

    interface Audience {
        int getUtcHour();
        long getVisitors();
        long getUnidentified();
    }

    // A browser can open several booth QRs in the same hour and across several dates.
    @Query("""
            select -1 as utcHour, count(distinct v.visitorKey) as visitors,
                count(v.id) - count(v.visitorKey) as unidentified
            from QrVisit v join v.placement p
            where p.event.id = :eventId and p.boothId is not null
              and v.visitedAt >= :start and v.visitedAt < :end
            union all
            select hour(v.visitedAt), count(distinct v.visitorKey), count(v.id) - count(v.visitorKey)
            from QrVisit v join v.placement p
            where p.event.id = :eventId and p.boothId is not null
              and v.visitedAt >= :start and v.visitedAt < :end
            group by hour(v.visitedAt)
            """)
    List<Audience> audience(Long eventId, LocalDateTime start, LocalDateTime end);

    // Measure inactivity before collapsing consecutive scans of the same booth.
    // A null origin marks the first stop of a session, including a return to the
    // same booth after a timeout. Only dedicated QR visits enter these windows.
    String STOPS = """
            with ordered_scans as (
                select v.id, v.visitor_key, v.visited_at, p.booth_id,
                    lag(v.visited_at) over (partition by v.visitor_key order by v.visited_at, v.id) as prev_at,
                    lag(p.booth_id) over (partition by v.visitor_key order by v.visited_at, v.id) as prev_booth
                from qr_visit v join qr_placement p on p.code = v.placement_code
                where p.event_id = :eventId and p.booth_id is not null and v.visitor_key is not null
                  and v.visited_at >= :start and v.visited_at < :end
            ), arrivals as (
                select id, visitor_key, visited_at, booth_id,
                    case when visited_at < timestampadd(minute, :timeout, prev_at) then prev_booth end as origin
                from ordered_scans
            ), stops as (
                select * from arrivals where origin is null or origin <> booth_id
            )
            """;

    interface Edge {
        int getUtcHour();
        Long getOrigin();
        Long getDestination();
        long getVisits();
    }

    @Query(value = STOPS + """
            select hour(visited_at) as utcHour, origin, booth_id as destination, count(*) as visits
            from stops group by hour(visited_at), origin, booth_id
            """, nativeQuery = true)
    List<Edge> edges(Long eventId, LocalDateTime start, LocalDateTime end, long timeout);

    interface Route {
        int getUtcHour();
        String getSteps();
        int getOverflow();
        long getPathCount();
        long getTotalSessions();
        long getMultiSessions();
    }

    // Derive whole-session and hourly paths from the same compressed stops. Keep
    // the calendar day in the segment key until paths are built, even for a
    // session that spans more than one day. If an hour starts with a transition,
    // prefix the preceding booth as its origin without adding another visit.
    @Query(value = STOPS + """
            , sessions as (
                select id, visitor_key, visited_at, booth_id, origin,
                    sum(case when origin is null then 1 else 0 end)
                        over (partition by visitor_key order by visited_at, id) as session_no
                from stops
            ), intervals as (
                select s.*,
                    case when by_hour = 1 then hour(visited_at) else -1 end as bucket,
                    case when by_hour = 1 then cast(visited_at as date) end as segment_date
                from sessions s cross join (select 0 as by_hour union all select 1) levels
            ), numbered as (
                select visitor_key, session_no, bucket, segment_date, booth_id, origin,
                    row_number() over (partition by visitor_key, session_no, segment_date, bucket
                        order by visited_at, id) as step_no,
                    first_value(origin) over (partition by visitor_key, session_no, segment_date, bucket
                        order by visited_at, id) as entry_booth
                from intervals
            ), routes as (
                select bucket,
                    group_concat(case
                        when entry_booth is not null and step_no = 1 then concat(entry_booth, ',', booth_id)
                        when step_no < :maxSteps or (step_no = :maxSteps and entry_booth is null)
                            then concat('', booth_id) end order by step_no) as steps,
                    max(case when step_no > :maxSteps or (step_no = :maxSteps and entry_booth is not null)
                        then 1 else 0 end) as overflow,
                    max(case when origin is not null then 1 else 0 end) as moved
                from numbered group by visitor_key, session_no, segment_date, bucket
            ), ranked as (
                select bucket, steps, overflow, moved, count(*) as path_count,
                    sum(count(*)) over (partition by bucket) as all_sessions,
                    sum(sum(moved)) over (partition by bucket) as multi_sessions,
                    row_number() over (partition by bucket
                        order by moved desc, count(*) desc, steps, overflow) as path_rank
                from routes group by bucket, steps, overflow, moved
            )
            select bucket as utcHour, steps, overflow, path_count as pathCount,
                all_sessions as totalSessions, multi_sessions as multiSessions
            from ranked where path_rank <= 5 and (moved = 1 or path_rank = 1)
            order by bucket, path_rank
            """, nativeQuery = true)
    List<Route> routes(Long eventId, LocalDateTime start, LocalDateTime end, long timeout, int maxSteps);
}
