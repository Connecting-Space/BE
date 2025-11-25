package CS.back.domain.board.repository;

import CS.back.domain.board.entity.Board;
import CS.back.domain.board.entity.BoardDocument;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;


public interface BoardMongoRepository extends MongoRepository<BoardDocument,String> {
    Optional<BoardDocument> findByMysqlId(Long mysqlId);
    void deleteByMysqlId(Long mysqlId);
}
