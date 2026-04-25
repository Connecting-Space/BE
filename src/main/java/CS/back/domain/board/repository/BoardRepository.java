package CS.back.domain.board.repository;

import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.board.entity.BoardScope;
import CS.back.domain.booth.entity.Booth;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface BoardRepository extends JpaRepository<Board,Long> {

    List<Board> findByBoothId(Long boothId);

    List<Board> findByEvent_Id(Long eventId);

    List<Board> findByEventIdAndScope(Long eventId, BoardScope scope);

    List<Board> findByAuthor_Id(Long authorId);

    @Query("""
        select b
        from Board b
        left join fetch b.booth bt
        left join fetch bt.owner o
        left join fetch b.event e
        where b.id = :id
    """)
    Optional<Board> findByIdWithBoothOwnerAndEvent(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Board b
        set b.commentsCount = coalesce(b.commentsCount, 0) + :delta
        where b.id = :id
    """)
    int updateCommentsCount(@Param("id") Long id, @Param("delta") int delta);

}
