package CS.back.domain.board.repository;

import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import CS.back.domain.booth.entity.Booth;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BoardRepository extends JpaRepository<Board,Long> {

    List<Board> findByBoothId(Long boothId);

    List<Board> findByEventId(Long eventId);
}
