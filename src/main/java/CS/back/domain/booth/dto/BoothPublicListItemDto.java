package CS.back.domain.booth.dto;

import CS.back.domain.booth.entity.BoothClaimStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 공개 이벤트 부스 목록 전용 — 소유자·방문자 raw 카운트 등 개인/내부 필드 제외.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BoothPublicListItemDto {

    private Long id;
    private String name;
    private String teamNumber;
    private String title;
    private String description;
    /** analytics BOOTH_VIEW 세션 집계(15초 burst + 30분 세션) */
    private Long cooldownViewCount;
    private Integer likesCount;
    private Integer commentsCount;
    private String titleImage;
    private String category;
    private BoothClaimStatus claimStatus;
}
