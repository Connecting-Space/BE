package CS.back.domain.admin.service;

import CS.back.domain.admin.dto.AdminBoothCountsUpdateRequest;
import CS.back.domain.admin.dto.ManualCommentRequest;
import CS.back.domain.admin.dto.ManualLikeRequest;
import CS.back.domain.booth.dto.BoothPublicListItemDto;
import java.util.List;

public interface AdminBoothService {
    void updateBoothCounts(Long boothId, AdminBoothCountsUpdateRequest req);

    void createManualBoothLike(Long boothId, ManualLikeRequest req, Long adminMemberId);

    void createManualBoothComment(Long boothId, ManualCommentRequest req, Long adminMemberId);

    List<BoothPublicListItemDto> listBooths();
}
