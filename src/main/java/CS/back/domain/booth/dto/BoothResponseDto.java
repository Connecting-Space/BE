package CS.back.domain.booth.dto;

import CS.back.domain.event.dto.EventSummaryDto;
import CS.back.domain.booth.entity.BoothClaimStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BoothResponseDto {

    private Long id;
    /** 부스 소유자(Member) ID — 클라이언트에서 수정 권한 판별에 사용 */
    private Long ownerId;
    private String ownerName;
    /** 부스 소유자 프로필 이미지. 없으면 null */
    private String ownerProfileImageUrl;
    private String name;
    private String teamNumber;
    private String title;
    private String link;
    private String description;
    private Integer viewCount;
    /** analytics BOOTH_VIEW 쿨다운 적용 조회 — 부스 운영 대시보드 「총 방문자 수」와 동일 기준 */
    private Long cooldownViewCount;
    private Boolean cooldownViewCountBackfilled;
    private Integer likesCount;
    private Integer visitorsCount;
    private Integer commentsCount;
    private String titleImage;
    private List<String> imageUrls;
    private List<LinkDto> links;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String category;
    private String awardTeam;
    private Set<EventSummaryDto> events;
    private BoothClaimStatus claimStatus;
    /** 요청자가 부스 운영자(소유·공동운영)인지 — ownerId 노출 없이 권한 UI 판별용 */
    private Boolean ownedByRequester;
}
