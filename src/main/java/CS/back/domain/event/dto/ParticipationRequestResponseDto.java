package CS.back.domain.event.dto;

import CS.back.domain.event.entity.ParticipationRequestStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ParticipationRequestResponseDto {
    private Long memberId;
    private String memberName;
    private ParticipationRequestStatus status;
    private String requestedAt;
}
