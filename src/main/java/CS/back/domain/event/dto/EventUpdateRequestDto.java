package CS.back.domain.event.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventUpdateRequestDto {

    private Long id;

    private String title;

    private String description;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private String location;

    /** null이면 기존 카테고리 유지, 배열이면 전체 교체 */
    @JsonDeserialize(using = FlexibleCategoriesDeserializer.class)
    private List<EventCategoryDto> categories;

    /** null이면 기존 수상팀 옵션 유지, 배열이면 전체 교체 */
    @JsonDeserialize(using = FlexibleCategoriesDeserializer.class)
    private List<EventCategoryDto> awardTeams;

    /** null이면 유지 */
    private Boolean inviteOnly;
}
