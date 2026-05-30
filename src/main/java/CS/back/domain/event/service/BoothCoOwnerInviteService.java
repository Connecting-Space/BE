package CS.back.domain.event.service;

import CS.back.domain.booth.dto.BoothOwnerMemberDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteMintRequestDto;
import CS.back.domain.event.dto.BoothCoOwnerInviteMintResponseDto;
import CS.back.domain.event.dto.BoothCoOwnerInvitePreviewDto;
import jakarta.servlet.http.HttpServletRequest;

public interface BoothCoOwnerInviteService {
    BoothCoOwnerInviteMintResponseDto mint(Long requesterMemberId, Long boothId, BoothCoOwnerInviteMintRequestDto body);

    void revoke(Long requesterMemberId, Long boothId, String rawToken);

    BoothCoOwnerInvitePreviewDto preview(String rawToken);

    BoothOwnerMemberDto claim(Long memberId, BoothCoOwnerInviteClaimRequestDto body, HttpServletRequest request);
}

