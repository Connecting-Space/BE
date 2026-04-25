package CS.back.domain.schedule.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EventScheduleRequestDto {


    private String category;

    @NotBlank
    @Size(max = 255, message = "제목은 최대 255자까지 입력 가능합니다.")
    private String title;

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private LocalDateTime endTime;

    @Size(max = 255, message = "위치는 최대 255자까지 입력 가능합니다.")
    private String location;

    @Size(max = 32, message = "카드 배경색은 최대 32자까지 입력 가능합니다.")
    private String cardBackgroundColor;

    @NotNull
    private Boolean notificationEnabled;

    @Positive
    private Integer notificationMinutesBefore;

}
