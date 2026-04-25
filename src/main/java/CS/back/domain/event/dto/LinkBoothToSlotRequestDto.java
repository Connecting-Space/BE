package CS.back.domain.event.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class LinkBoothToSlotRequestDto {
    @NotNull
    private Long boothId;
}
