package CS.back.domain.analytics.service;

import CS.back.domain.member.repository.MemberRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminAnalyticsMemberFilterResolver {

    private final MemberRepository memberRepository;

    public AdminAnalyticsMemberFilter resolve(Long memberFilterId, String memberName, String memberEmail) {
        if (memberFilterId != null) {
            return AdminAnalyticsMemberFilter.of(List.of(memberFilterId));
        }

        String name = normalize(memberName);
        String email = normalize(memberEmail);
        if (name == null && email == null) {
            return AdminAnalyticsMemberFilter.unrestricted();
        }

        List<Long> ids =
                memberRepository.findIdsForAdminFilter(name, email, name != null, email != null);
        if (ids.isEmpty()) {
            return AdminAnalyticsMemberFilter.of(List.of(-1L));
        }
        return AdminAnalyticsMemberFilter.of(ids);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
