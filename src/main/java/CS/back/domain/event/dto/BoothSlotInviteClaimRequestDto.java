package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BoothSlotInviteClaimRequestDto {
    @NotBlank
    private String token;

    @NotNull
    private Long boothId;

    @NotNull
    private Boolean contentPolicyAgreed;

    @NotBlank
    private String consentVersion;

    /** 이벤트에 카테고리가 정의된 경우 허용 목록에 포함되어야 합니다. */
    private String category;
}
