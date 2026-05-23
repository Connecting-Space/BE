package CS.back.domain.event.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BoothClaimInvitePreviewDto {
    private Long eventId;
    private String eventTitle;
    private Long boothId;
    private String boothName;
    private String boothTitle;
    private String currentOwnerName;
}

