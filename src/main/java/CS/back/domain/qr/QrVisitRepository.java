package CS.back.domain.qr;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface QrVisitRepository extends JpaRepository<QrVisit, Long> {
    @Query("""
            select v from QrVisit v join fetch v.placement p
            where v.token = :token and p.event.id = :eventId and v.visitorKey = :visitorKey
              and p.event.isPublic = true and p.event.deletedAt is null
              and v.visitedAt > :cutoff and v.visitedAt <= :now
            """)
    Optional<QrVisit> activeVisit(String token, Long eventId, String visitorKey,
                                  LocalDateTime cutoff, LocalDateTime now);

    interface Audience {
        String getCode();
        long getVisitors();
        long getUnidentified();
    }

    @Query("""
            select v.placement.code as code, count(distinct v.visitorKey) as visitors,
                count(v) - count(v.visitorKey) as unidentified
            from QrVisit v
            where v.placement.event.id = :eventId and v.visitedAt >= :start and v.visitedAt < :end
            group by v.placement.code
            """)
    List<Audience> audience(Long eventId, LocalDateTime start, LocalDateTime end);

    interface Bucket {
        String getCode();
        int getUtcHour();
        long getVisits();
    }

    @Query("""
            select v.placement.code as code, hour(v.visitedAt) as utcHour, count(v) as visits
            from QrVisit v
            where v.placement.event.id = :eventId and v.visitedAt >= :start and v.visitedAt < :end
            group by v.placement.code, hour(v.visitedAt)
            """)
    List<Bucket> hourly(Long eventId, LocalDateTime start, LocalDateTime end);

    interface Transition {
        String getCode();
        String getNextCode();
        long getVisits();
    }

    // Look ahead beyond the final KST midnight, but count only departures in the report.
    // Remove booklet scans before LEAD. They cannot be stops or extend the timeout.
    // LEAD is computed before removing self-transitions so A → A → B counts once.
    @Query(value = """
            select code, next_code as nextCode, count(*) as visits
            from (
                select p.code, v.visited_at,
                    lead(p.code) over (partition by v.visitor_key order by v.visited_at, v.id) as next_code,
                    lead(v.visited_at) over (partition by v.visitor_key order by v.visited_at, v.id) as next_at
                from qr_visit v join qr_placement p on p.code = v.placement_code
                where p.event_id = :eventId and p.booklet_booth_id is null and v.visitor_key is not null
                  and v.visited_at >= :start and v.visited_at < :lookahead
            ) sequenced
            where visited_at < :end and code <> next_code
              and next_at < timestampadd(minute, :timeout, visited_at)
            group by code, next_code
            order by code, visits desc, next_code
            """, nativeQuery = true)
    List<Transition> transitions(Long eventId, LocalDateTime start, LocalDateTime end,
                                 LocalDateTime lookahead, long timeout);
}
