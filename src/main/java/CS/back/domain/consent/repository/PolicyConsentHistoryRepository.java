package CS.back.domain.consent.repository;

import CS.back.domain.consent.entity.PolicyConsentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyConsentHistoryRepository extends JpaRepository<PolicyConsentHistory, Long> {
    void deleteByMember_Id(Long memberId);
}
