package CS.back.domain.booth.repository;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import java.util.List;
import java.util.Optional;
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

    @Query("""
    select new CS.back.domain.booth.dto.BoothResponseDto(
        b.id,
        o.id,
        o.name,
        o.profileImageUrl,
        b.name,
        b.title,
        b.description,
        b.viewCount,
        b.likesCount,
        b.visitorsCount,
        b.commentsCount,
        b.titleImage,
        b.createdAt,
        b.updatedAt,
        b.category
    )
    from Event e
    join e.booths b
    join b.owner o
    where e.id = :eventId
""")
    List<BoothResponseDto> findBoothDtosByEventId(@Param("eventId") Long eventId);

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

    Boolean existsByIdAndOwnerId(Long boothId, Long ownerId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Booth b
        set b.commentsCount = coalesce(b.commentsCount, 0) + :delta
        where b.id = :id
    """)
    int updateCommentsCount(@Param("id") Long id, @Param("delta") int delta);
}
