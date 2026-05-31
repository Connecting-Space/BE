package CS.back.domain.member.service;

import CS.back.domain.member.dto.AdminMemberPageResponseDto;

public interface AdminMemberService {
    AdminMemberPageResponseDto listMembers(String name, String email, int page, int size);
}
