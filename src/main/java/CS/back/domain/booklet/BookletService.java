package CS.back.domain.booklet;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.Status;
import CS.back.domain.event.mapper.EventMapper;
import CS.back.domain.qr.EventBoothLinks;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookletService {
    private final EntityManager em;
    private final EventBoothLinks links;
    private final ObjectMapper mapper;

    public record Detail(Long eventId, String title, String location, LocalDateTime startDate, LocalDateTime endDate,
                         Status status, String description, List<Work> booths, BookletDraft draft) {}
    public record Work(Long boothId, String title, String name, String teamNumber, String category,
                       String description, String awardTeam, String titleImage) {}

    @Transactional(readOnly = true)
    public Detail get(Long eventId) {
        var event = event(eventId, LockModeType.NONE);
        var ids = links.collectLinkedBoothIds(event);
        // A direct projection keeps the complete source text without loading authors or analytics.
        var works = ids.isEmpty() ? List.<Work>of() : em.createQuery("""
                select b.id, b.title, b.name, b.teamNumber, b.category, b.description, b.awardTeam, b.titleImage
                from Booth b where b.id in :ids and b.deletedAt is null order by b.id
                """, Work.class).setParameter("ids", ids).getResultList();
        var status = event.getStatus() == Status.CANCELLED ? Status.CANCELLED
                : EventMapper.resolveStatusBySchedule(event.getStartDate(), event.getEndDate(), LocalDateTime.now());
        return new Detail(eventId, event.getTitle(), event.getLocation(), event.getStartDate(), event.getEndDate(),
                status, event.getDescription(), works, readDraft(eventId, works));
    }

    private BookletDraft readDraft(Long eventId, List<Work> works) {
        var stored = em.find(EventBooklet.class, eventId);
        if (stored == null) return null;
        try {
            var draft = mapper.readValue(stored.getDraftJson(), BookletDraft.class);
            // The lineup may have changed since the organizer last saved the draft.
            var current = works.stream().map(Work::boothId).collect(Collectors.toSet());
            return new BookletDraft(draft.title(), draft.intro(),
                    draft.entries().stream().filter(e -> current.contains(e.boothId())).toList());
        } catch (JsonProcessingException ex) {
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "저장된 작품집을 읽지 못했습니다.");
        }
    }

    @Transactional
    public BookletDraft save(Long eventId, BookletDraft draft) {
        // Lock the parent even on first save, when the event has no draft row to lock yet.
        var event = event(eventId, LockModeType.PESSIMISTIC_WRITE);
        var ids = new HashSet<Long>();
        for (var entry : draft.entries()) {
            if (!ids.add(entry.boothId())) {
                throw new ApiException(ErrorCode.BAD_REQUEST, "작품집에 중복된 부스가 있습니다.");
            }
        }
        if (!ids.isEmpty() && (!links.collectLinkedBoothIds(event).containsAll(ids)
                || em.createQuery("select count(b) from Booth b where b.id in :ids and b.deletedAt is null", Long.class)
                        .setParameter("ids", ids).getSingleResult() != ids.size())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "이 행사에 연결된 부스만 저장할 수 있습니다.");
        }
        try {
            String json = mapper.writeValueAsString(draft);
            var stored = em.find(EventBooklet.class, eventId);
            if (stored == null) em.persist(new EventBooklet(event, json));
            else stored.replace(json);
            return draft;
        } catch (JsonProcessingException ex) {
            throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR, "작품집을 저장하지 못했습니다.");
        }
    }

    private Event event(Long id, LockModeType lock) {
        var event = em.find(Event.class, id, lock);
        if (event == null || event.isDeleted()) throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        return event;
    }
}
