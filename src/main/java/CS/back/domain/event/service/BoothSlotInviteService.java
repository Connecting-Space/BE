package CS.back.domain.event.service;

import CS.back.domain.event.dto.BoothSlotInviteClaimRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintRequestDto;
import CS.back.domain.event.dto.BoothSlotInviteMintResponseDto;
import CS.back.domain.event.dto.BoothSlotInvitePreviewDto;
import CS.back.domain.event.dto.LinkBoothToSlotResponseDto;

public interface BoothSlotInviteService {

    BoothSlotInviteMintResponseDto mint(Long operatorMemberId, Long eventId, BoothSlotInviteMintRequestDto dto);

    void revoke(Long operatorMemberId, Long eventId, String rawToken);

    BoothSlotInvitePreviewDto preview(String rawToken);

    LinkBoothToSlotResponseDto claim(Long memberId, BoothSlotInviteClaimRequestDto dto);
}
