package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminBoothCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualCommentRequest;
import CS.back.domain.admin.dto.ManualLikeRequest;

public interface AdminBoothService {
    void updateBoothCounts(Long boothId, AdminBoothCountsUpdateRequest req);

    void createManualBoothLike(Long boothId, ManualLikeRequest req);

    void createManualBoothComment(Long boothId, ManualCommentRequest req);
}
