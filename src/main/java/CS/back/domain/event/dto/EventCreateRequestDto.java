package CS.back.domain.event.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EventCreateRequestDto {

    @NotBlank(message = "행사 이름은 필수로 입력해야 합니다.")
    private String title;

    @NotEmpty(message = "행사 설명은 필수로 입력해야 합니다.")
    private String description;

    @NotNull(message = "행사 시작 날짜는 필수로 입력해야 합니다.")
    private LocalDateTime startDate;

    @NotNull(message = "행사 종료 날짜는 필수로 입력해야 합니다.")
    private LocalDateTime endDate;

    @NotBlank(message = "행사 위치는 필수로 입력해야 합니다.")
    private String location;

    /** 주최자 정의 부스 카테고리(빈 배열 가능). 문자열 배열·{label,color} 객체 배열 모두 허용. */
    @JsonDeserialize(using = FlexibleCategoriesDeserializer.class)
    private List<EventCategoryDto> categories;

    /** 주최자 정의 수상팀 옵션(빈 배열 가능). 문자열 배열·{label,color} 객체 배열 모두 허용. */
    @JsonDeserialize(using = FlexibleCategoriesDeserializer.class)
    private List<EventCategoryDto> awardTeams;

    /** true면 공개 참가 신청(승인 요청) 비허용 */
    private Boolean inviteOnly;
}
