package CS.back.domain.event.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BoothSlotInviteMintResponseDto {
    /** 한 번만 표시 — 클라이언트가 초대 URL을 구성합니다. */
    private String token;
}
