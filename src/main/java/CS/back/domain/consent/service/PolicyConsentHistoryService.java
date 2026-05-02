package CS.back.domain.consent.service;

import CS.back.domain.consent.entity.PolicyConsentActionType;
import CS.back.domain.consent.entity.PolicyConsentHistory;
import CS.back.domain.consent.repository.PolicyConsentHistoryRepository;
import CS.back.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PolicyConsentHistoryService {

    private static final String TERMS_VERSION = "terms-v1";
    private static final String PRIVACY_POLICY_VERSION = "privacy-v1";

    private final PolicyConsentHistoryRepository policyConsentHistoryRepository;

    @Transactional
    public void recordRequiredPolicyConsent(Member member, PolicyConsentActionType actionType) {
        PolicyConsentHistory history = new PolicyConsentHistory();
        history.setMember(member);
        history.setActionType(actionType);
        history.setTermsAgreed(Boolean.TRUE);
        history.setPrivacyPolicyAgreed(Boolean.TRUE);
        history.setTermsVersion(TERMS_VERSION);
        history.setPrivacyPolicyVersion(PRIVACY_POLICY_VERSION);
        policyConsentHistoryRepository.save(history);
    }
}
