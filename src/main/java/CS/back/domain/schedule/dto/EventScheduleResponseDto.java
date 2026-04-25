package CS.back.domain.schedule.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
public class EventScheduleResponseDto {

    private Long scheduleId;
    private Long eventId;
    private String category;
    private String title;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String location;
    private String cardBackgroundColor;
    private Integer displayOrder;
    private boolean notificationEnabled;
    private Integer notificationMinutesBefore;

}
