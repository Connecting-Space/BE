package CS.back.domain.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ManualLikeRequest {
    private Long memberId;
    private String createdAt; // ISO-8601 string, optional
    private Long eventId; // optional
}
