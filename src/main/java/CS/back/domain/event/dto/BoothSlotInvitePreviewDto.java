package CS.back.domain.event.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BoothSlotInvitePreviewDto {
    private Long eventId;
    private String eventTitle;
    private String slotId;
    private List<EventCategoryDto> categories;
    private boolean inviteOnly;
}
