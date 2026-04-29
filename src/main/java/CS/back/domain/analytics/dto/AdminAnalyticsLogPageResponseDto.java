package CS.back.domain.analytics.dto;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AdminAnalyticsLogPageResponseDto {
    private List<AdminAnalyticsLogItemDto> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean hasNext;
}
