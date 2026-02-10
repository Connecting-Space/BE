package CS.back.domain.comment.repository;

import CS.back.domain.comment.entity.Comment;
import CS.back.global.entity.TargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(TargetType targetType, Long targetId);
    List<Comment> findByTargetTypeAndTargetIdAndParentIsNullOrderByCreatedAtDesc(TargetType targetType, Long targetId);
}
