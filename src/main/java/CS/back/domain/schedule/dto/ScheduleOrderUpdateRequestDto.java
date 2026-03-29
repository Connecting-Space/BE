package CS.back.domain.schedule.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleOrderUpdateRequestDto {

    @Valid
    @NotEmpty
    private List<ScheduleOrderGroupDto> groups;
}
