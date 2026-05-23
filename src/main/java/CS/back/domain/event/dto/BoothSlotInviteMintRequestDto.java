package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BoothSlotInviteMintRequestDto {
    @NotBlank
    private String slotId;

    /** 허용 프리셋: 1, 24, 72, 168 (시간). null이면 기본 168. */
    private Integer expiresInHours;
}
