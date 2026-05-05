package CS.back.domain.booth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    @Size(max = 80, message = "링크 라벨은 80자 이하로 입력해주세요.")
    private String label; // "유튜브", "웹사이트"

    @NotBlank(message = "링크 URL은 필수입니다.")
    @Size(max = 2048, message = "링크 URL은 2048자 이하로 입력해주세요.")
    private String url;   // "https://..."
}
