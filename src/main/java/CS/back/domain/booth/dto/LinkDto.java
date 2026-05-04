package CS.back.domain.booth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LinkDto {
    @NotBlank(message = "링크 라벨은 필수입니다.")
    private String label; // "유튜브", "웹사이트"

    @NotBlank(message = "링크 URL은 필수입니다.")
    private String url;   // "https://..."
}
