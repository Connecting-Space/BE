package CS.back.domain.event.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class EventSummaryDto {
    private Long id;
    private String title;
}
