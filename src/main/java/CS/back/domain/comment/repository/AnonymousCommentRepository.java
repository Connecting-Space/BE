package CS.back.domain.comment.repository;

import CS.back.domain.comment.entity.AnonymousComment;
import CS.back.global.entity.TargetType;
import javax.xml.stream.events.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnonymousCommentRepository extends JpaRepository<AnonymousComment, Long> {
    List<AnonymousComment> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(TargetType targetType, Long targetId);
}
