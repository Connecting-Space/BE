package CS.back.domain.member.entity;

import lombok.Getter;

@Getter
public enum Role {
    //사용자인지 관리자인지만 구분
    ORGANIZER, BOOTH_OWNER, USER, ADMIN
}
