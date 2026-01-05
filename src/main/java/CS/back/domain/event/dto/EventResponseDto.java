package CS.back.domain.event.dto;

import CS.back.domain.event.entity.Status;
import java.util.List;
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
    private String mapLayout;

    private Integer viewCount;

    private Integer likesCount;

    private Integer sharesCount;

    private Integer visitorsCount;

    private Integer commentsCount;

    private String titleImage;

    private List<String> imageUrls;

    private Long hostId;
    private String hostName;
}
