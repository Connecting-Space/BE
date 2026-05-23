package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BoothSlotInviteRevokeRequestDto {
    @NotBlank
    private String token;
}

