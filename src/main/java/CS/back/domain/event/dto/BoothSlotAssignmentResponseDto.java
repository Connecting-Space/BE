package CS.back.domain.event.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BoothSlotAssignmentResponseDto {
    private String slotId;
    private Long memberId;
    private Long linkedBoothId;
    /** 배치도 맵 JSON과 무관하게 슬롯 칸 표시용(공개 조회 허용) */
    private String memberName;
}
