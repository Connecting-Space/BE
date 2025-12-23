package CS.back.domain.booth.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class BoothResponseDto {

    private Long id;
    private String name;
    private String title;
    private String description;
    private Integer viewCount;
    private Integer likesCount;
    private Integer visitorsCount;
    private Integer commentsCount;
    private String titleImage;
    private String category;

}
