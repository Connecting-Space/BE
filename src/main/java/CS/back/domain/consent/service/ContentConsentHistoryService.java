package CS.back.domain.consent.service;

import CS.back.domain.consent.entity.ContentConsentActionType;
import CS.back.domain.consent.entity.ContentConsentHistory;
import CS.back.domain.consent.repository.ContentConsentHistoryRepository;
import CS.back.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContentConsentHistoryService {

    private final ContentConsentHistoryRepository contentConsentHistoryRepository;

    @Transactional
    public void record(
            Member member,
            ContentConsentActionType actionType,
            String consentVersion,
            Long eventId,
            Long boothId,
            String slotId) {
        ContentConsentHistory history = new ContentConsentHistory();
        history.setMember(member);
        history.setActionType(actionType);
        history.setConsentVersion(consentVersion);
        history.setEventId(eventId);
        history.setBoothId(boothId);
        history.setSlotId(slotId);
        contentConsentHistoryRepository.save(history);
    }
}
