package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminEventCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualEventLikeRequest;
import CS.back.domain.admin.dto.ManualEventCommentRequest;
import CS.back.domain.event.dto.EventResponseDto;
import java.util.List;

public interface AdminEventService {
    void updateEventCounts(Long eventId, AdminEventCountsUpdateRequest req);
    void createManualEventLike(Long eventId, ManualEventLikeRequest req, Long adminMemberId);
    void createManualEventComment(Long eventId, ManualEventCommentRequest req, Long adminMemberId);
    List<EventResponseDto> listEvents();
}
