package CS.back.domain.comment.repository;

import CS.back.domain.comment.entity.Comment;
import CS.back.global.entity.TargetType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    // 루트 페이징: depth=0 AND rootId=id 사용
    @Query("""
        select c.id
        from Comment c
        where c.targetType = :type
          and c.targetId = :targetId
          and c.depth = 0
        order by c.createdAt desc
    """)
    List<Long> findRootIds(@Param("type") TargetType type,
                           @Param("targetId") Long targetId,
                           Pageable pageable);

    // 루트들 + member 로딩
    @Query("""
        select c
        from Comment c
        left join fetch c.member
        where c.id in :ids
    """)
    List<Comment> findByIdInFetchMember(@Param("ids") Collection<Long> ids);

    // 해당 루트들의 "1뎁스 replies"만 한 번에 로딩 + member + parent
    @Query("""
        select c
        from Comment c
        left join fetch c.member
        left join fetch c.parent
        where c.rootId in :rootIds
          and c.depth = 1
        order by c.createdAt asc
    """)
    List<Comment> findDepth1RepliesByRootIdsFetch(@Param("rootIds") Collection<Long> rootIds);

    int countByParentId(Long parentId);

    /** 내가 작성한 댓글에 달린 대댓글(부모 작성자 기준) — 부모 삭제 전 정리 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            delete from Comment c
            where c.parent is not null
              and c.parent.member.id = :memberId
            """)
    int deleteRepliesWhereParentAuthoredByMember(@Param("memberId") Long memberId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Comment c where c.member.id = :memberId")
    int deleteByMemberId(@Param("memberId") Long memberId);

    /** 부스·게시글 삭제 시 해당 대상에 달린 댓글 전부 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Comment c where c.targetType = :targetType and c.targetId = :targetId")
    int deleteByTargetTypeAndTargetId(
            @Param("targetType") TargetType targetType, @Param("targetId") Long targetId);
}
