package CS.back.domain.admin.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ManualEventLikeRequest {
    private String createdAt; // optional, ISO-8601 or "yyyy-MM-dd HH:mm:ss.SSSSSS"
    private Long eventId; // optional context
}