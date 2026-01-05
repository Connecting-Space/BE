package CS.back.domain.booth.dto;


import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateRequestDto {

    private String name;
    private String title;
    private String description;
    private String link;
}
