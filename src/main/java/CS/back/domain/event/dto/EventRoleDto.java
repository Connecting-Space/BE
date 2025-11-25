package CS.back.domain.event.dto;

import CS.back.domain.event.entity.EventRoleType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventRoleDto {
    private Long memberId;
    private Long eventId;
    private EventRoleType role;
}

