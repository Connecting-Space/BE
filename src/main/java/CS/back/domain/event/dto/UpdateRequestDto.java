package CS.back.domain.event.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRequestDto {

    private Long id;

    private String title;

    private String description;

    private String startDate;

    private String endDate;

    private String location;
}
