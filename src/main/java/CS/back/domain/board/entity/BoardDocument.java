package CS.back.domain.board.entity;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "boards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BoardDocument {

    @Id
    private String id;

    /** sparse: mysqlId 없는(구버전 임시) 문서와 공존, 값이 있는 문서만 유니크 보장 */
    @Indexed(unique = true, sparse = true)
    private Long mysqlId;

    private String title;

    private String titleImage;

    private String description;

    private List<ContentDto> contents;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContentDto {
        private String type;
        private String value;
    }
}
