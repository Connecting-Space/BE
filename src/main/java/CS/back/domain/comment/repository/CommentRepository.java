package CS.back.domain.comment.repository;

import CS.back.domain.comment.entity.Comment;
import CS.back.global.entity.TargetType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
