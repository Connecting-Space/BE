package CS.back.domain.consent.repository;

import CS.back.domain.consent.entity.ContentConsentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentConsentHistoryRepository extends JpaRepository<ContentConsentHistory, Long> {
    void deleteByMember_Id(Long memberId);
}
