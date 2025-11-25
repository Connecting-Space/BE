package CS.back.domain.event.dto;

import CS.back.domain.event.entity.Status;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventResponseDto {

    private Long id;

    private String title;

    private String description;

    private String startDate;

    private String endDate;

    private Status status;

    private String location;

    private String titleImage;
}
