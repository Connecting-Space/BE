package CS.back.domain.schedule.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;

@Getter
public class ScheduleOrderGroupDto {

    @NotNull
    private LocalDateTime startTime;

    @NotEmpty
    private List<Long> scheduleIdsInOrder;
}
