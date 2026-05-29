package CS.back.domain.eventBookmark.repository;

import CS.back.domain.eventBookmark.entity.EventBookmark;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventBookmarkRepository extends JpaRepository<EventBookmark, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventBookmark eb where eb.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    boolean existsByMemberIdAndEventId(Long memberId, Long eventId);

    int countByEventId(Long eventId);

    void deleteByMemberIdAndEventId(Long memberId, Long eventId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventBookmark eb where eb.event.id = :eventId")
    void deleteByEvent_Id(@Param("eventId") Long eventId);

    /** event만 fetch (eventRoles는 컬렉션이라 Page와 함께 쓰면 DB 페이징 불가 → HHH90003004) */
    @EntityGraph(attributePaths = "event")
    Page<EventBookmark> findAllByMemberId(Long memberId, Pageable pageable);
}
