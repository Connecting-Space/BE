package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BoothClaimInviteMintRequestDto {
    @NotNull
    private Long boothId;

    /** 허용 프리셋: 1, 24, 72, 168 (시간). null이면 기본 168. */
    private Integer expiresInHours;
}

