package CS.back.domain.event.dto;

import CS.back.domain.event.entity.EventRoleType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventRoleDto {
    private Long memberId;
    private Long eventId;
    private EventRoleType role;
    /** 목록 조회 시 회원 표시명 (단건 배정/변경 응답에도 포함 가능) */
    private String memberName;
}

