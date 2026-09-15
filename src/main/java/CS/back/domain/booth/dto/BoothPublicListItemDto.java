package CS.back.domain.booth.dto;

import CS.back.domain.booth.entity.BoothClaimStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 공개 이벤트 부스 목록 전용 — 소유자·방문자 raw 카운트 등 개인/내부 필드 제외.
 */
@Getter
@Setter
@NoArgsConstructor
public class BoothPublicListItemDto {

    private Long id;
    private String name;
    private String teamNumber;
    private String title;
    private String description;
    /** analytics BOOTH_VIEW 세션 집계(15초 burst + 30분 세션) */
    private Long cooldownViewCount;
    private Boolean cooldownViewCountBackfilled;
    private Integer likesCount;
    private Integer commentsCount;
    private String titleImage;
    private String category;
    private String awardTeam;
    private BoothClaimStatus claimStatus;
    /** 목록 카드 표시용 description 요약과 별도 — 서비스에서 set, 클라이언트 통합 검색 전용 */
    private String searchText;

    /** JPQL projection — {@link #searchText}는 조회 후 서비스에서 설정 */
    public BoothPublicListItemDto(
            Long id,
            String name,
            String teamNumber,
            String title,
            String description,
            Long cooldownViewCount,
            Boolean cooldownViewCountBackfilled,
            Integer likesCount,
            Integer commentsCount,
            String titleImage,
            String category,
            String awardTeam,
            BoothClaimStatus claimStatus) {
        this.id = id;
        this.name = name;
        this.teamNumber = teamNumber;
        this.title = title;
        this.description = description;
        this.cooldownViewCount = cooldownViewCount;
        this.cooldownViewCountBackfilled = cooldownViewCountBackfilled;
        this.likesCount = likesCount;
        this.commentsCount = commentsCount;
        this.titleImage = titleImage;
        this.category = category;
        this.awardTeam = awardTeam;
        this.claimStatus = claimStatus;
    }
}
