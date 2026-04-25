package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ApproveBoothSlotRequestDto {
    @NotNull
    private Long targetMemberId;

    @NotBlank
    private String slotId;
}
