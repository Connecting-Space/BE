package CS.back.domain.event.dto;

import lombok.Data;

@Data
public class BoothCoOwnerInviteMintRequestDto {
    /** 허용 프리셋: 1, 24, 72, 168 (시간). null이면 기본 168. */
    private Integer expiresInHours;
}

