package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BoothClaimInviteClaimRequestDto {
    @NotBlank
    private String token;
}

