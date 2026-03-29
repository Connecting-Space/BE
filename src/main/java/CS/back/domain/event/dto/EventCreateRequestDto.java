package CS.back.domain.event.dto;

import CS.back.domain.event.entity.Status;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class EventCreateRequestDto {

    @NotBlank(message = "행사 이름은 필수로 입력해야 합니다.")
    private String title;

    @NotEmpty(message = "행사 설명은 필수로 입력해야 합니다.")
    private String description;

    @NotEmpty(message = "일정은 필수로 입력해야 합니다.")
    private Status status;

    @NotNull(message = "행사 시작 날짜는 필수로 입력해야 합니다.")
    private LocalDateTime startDate;

    @NotNull(message = "행사 종료 날짜는 필수로 입력해야 합니다.")
    private LocalDateTime endDate;

    @NotBlank(message = "행사 위치는 필수로 입력해야 합니다.")
    private String location;
}
