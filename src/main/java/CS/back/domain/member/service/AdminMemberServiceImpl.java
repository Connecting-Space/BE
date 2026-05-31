package CS.back.domain.member.service;

import CS.back.domain.member.dto.AdminMemberItemDto;
import CS.back.domain.member.dto.AdminMemberPageResponseDto;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.OAuthProvider;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.util.ApiDateTimeFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberServiceImpl implements AdminMemberService {

    private final MemberRepository memberRepository;

    @Override
    public AdminMemberPageResponseDto listMembers(String name, String email, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"));

        String nameQuery = normalize(name);
        String emailQuery = normalize(email);

        Page<Member> memberPage =
                memberRepository.findAllForAdmin(
                        nameQuery,
                        emailQuery,
                        nameQuery != null,
                        emailQuery != null,
                        pageable);

        return AdminMemberPageResponseDto.builder()
                .content(memberPage.getContent().stream().map(this::toItemDto).toList())
                .page(memberPage.getNumber())
                .size(memberPage.getSize())
                .totalElements(memberPage.getTotalElements())
                .totalPages(memberPage.getTotalPages())
                .hasNext(memberPage.hasNext())
                .build();
    }

    private AdminMemberItemDto toItemDto(Member member) {
        OAuthProvider oauth = member.getOauthProvider();
        return AdminMemberItemDto.builder()
                .id(member.getId())
                .email(member.getEmail())
                .signupDedupKey(member.getSignupDedupKey())
                .oauthProvider(oauth != null ? oauth.name() : null)
                .oauthProviderId(member.getOauthProviderId())
                .name(member.getName())
                .address(member.getAddress())
                .gender(member.getGender())
                .birthday(member.getBirthday())
                .profileCompleted(member.isProfileCompleted())
                .profileImageUrl(member.getProfileImageUrl())
                .role(member.getRole() != null ? member.getRole().name() : null)
                .termsAgreedAt(ApiDateTimeFormat.format(member.getTermsAgreedAt()))
                .privacyPolicyAgreedAt(ApiDateTimeFormat.format(member.getPrivacyPolicyAgreedAt()))
                .createdAt(ApiDateTimeFormat.format(member.getCreatedAt()))
                .updatedAt(ApiDateTimeFormat.format(member.getUpdatedAt()))
                .build();
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
