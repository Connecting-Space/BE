package CS.back.domain.boothLike.service;

import CS.back.domain.boothLike.dto.BoothLikeResponseDto;
import CS.back.domain.boothLike.dto.BoothLikeStatusDto;

public interface BoothLikeService {

    BoothLikeResponseDto createBoothLike(Long memberId, Long boothId, Long eventId);

    BoothLikeResponseDto deleteBoothLike(Long memberId, Long boothId);

    BoothLikeStatusDto getStatus(Long memberId, Long boothId);
}
