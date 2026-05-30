package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.event.dto.BoothClaimInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothClaimInviteMintRequestDto;
import CS.back.domain.event.dto.BoothClaimInviteMintResponseDto;
import CS.back.domain.event.dto.BoothClaimInvitePreviewDto;
import jakarta.servlet.http.HttpServletRequest;

public interface BoothClaimInviteService {
    BoothClaimInviteMintResponseDto mint(Long operatorMemberId, Long eventId, BoothClaimInviteMintRequestDto body);

    void revoke(Long operatorMemberId, Long eventId, String rawToken);

    BoothClaimInvitePreviewDto preview(String rawToken);

    BoothResponseDto claim(Long memberId, BoothClaimInviteClaimRequestDto body, HttpServletRequest request);
}

