package CS.back.domain.boardLike.repository;

import CS.back.domain.boardLike.entity.BoardLike;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoardLikeRepository extends JpaRepository<BoardLike, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoardLike bl where bl.member.id = :memberId")
    void deleteByMemberId(@Param("memberId") Long memberId);

    boolean existsByMemberIdAndBoardId(Long memberId, Long boardId);

    @Query("""
            select bl from BoardLike bl
            join fetch bl.board b
            left join fetch b.event
            left join fetch b.booth
            where bl.member.id = :memberId
            order by bl.createdAt desc
            """)
    Page<BoardLike> findAllByMemberIdWithBoard(@Param("memberId") Long memberId, Pageable pageable);

    long countByBoardId(Long boardId);

    void deleteByMemberIdAndBoardId(Long memberId, Long boardId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from BoardLike bl where bl.board.id = :boardId")
    void deleteByBoard_Id(@Param("boardId") Long boardId);
}
