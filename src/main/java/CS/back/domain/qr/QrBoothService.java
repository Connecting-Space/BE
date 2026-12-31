package CS.back.domain.qr;

import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventRepository;
import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QrBoothService {
    private final EventRepository events;
    private final QrPlacementRepository placements;
    private final EventBoothLinks links;
    private final EntityManager entityManager;
    private final QrService qr;
    private final QrBoothTrafficService traffic;

    public record Booth(Long boothId, String title) {}
    public record Code(Long boothId, String code, Long eventId, String eventTitle, QrSource source) {}
    public record Report(List<QrService.Row> rows, List<Booth> booths, QrBoothTrafficService.Report traffic,
                         List<QrBoothTrafficService.Hourly> hourly, List<QrService.SourceStats> sources) {}

    public Report report(Long eventId, LocalDate from, LocalDate to) {
        var event = events.findById(eventId).filter(e -> !e.isDeleted()).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        var summary = traffic.summary(eventId, from, to);
        return new Report(qr.report(eventId, from, to), currentBooths(event), summary.traffic(), summary.hourly(),
                qr.sources(eventId, from, to));
    }

    private List<Booth> currentBooths(Event event) {
        var ids = links.collectLinkedBoothIds(event);
        if (ids.isEmpty()) return List.of();
        return entityManager.createQuery("""
                select b.id, b.title from Booth b
                where b.id in :ids and b.deletedAt is null order by b.id
                """, Booth.class).setParameter("ids", ids).getResultList();
    }

    /** Reuse the same code for retries and reprints, including concurrent batch and individual requests. */
    @Transactional
    public List<Code> issue(Long eventId, Long boothId) {
        return issue(eventId, boothId == null ? null : List.of(boothId), QrSource.BOOTH);
    }

    @Transactional
    public List<Code> issueBooklet(Long eventId, List<Long> boothIds) {
        if (boothIds == null || boothIds.isEmpty() || boothIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(boothIds).size() != boothIds.size()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "수록할 부스를 중복 없이 선택해 주세요.");
        }
        return issue(eventId, boothIds, QrSource.BOOKLET);
    }

    private List<Code> issue(Long eventId, List<Long> boothIds, QrSource source) {
        var event = entityManager.find(Event.class, eventId, LockModeType.PESSIMISTIC_WRITE);
        if (event == null || event.isDeleted()) throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        var targets = currentBooths(event);
        if (boothIds != null) {
            var byId = new HashMap<Long, Booth>();
            targets.forEach(b -> byId.put(b.boothId(), b));
            targets = boothIds.stream().map(byId::get).toList();
        }
        if (targets.isEmpty() || targets.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ApiException(ErrorCode.BOOTH_NOT_FOUND, "행사에 연결된 부스를 확인해 주세요.");
        }

        var existing = new HashMap<Long, QrPlacement>();
        var labels = new HashSet<String>();
        for (var placement : placements.findByEventIdOrderByLabel(eventId)) {
            labels.add(placement.getLabel().toLowerCase(Locale.ROOT));
            if (placement.source() == source) existing.put(placement.destination(), placement);
        }
        var issued = new ArrayList<Code>();
        for (var booth : targets) {
            var placement = existing.get(booth.boothId());
            if (placement == null) {
                String prefix = (source == QrSource.BOOKLET ? "책자 #" : "부스 #") + booth.boothId();
                String label = (prefix + " · " + booth.title()).replaceAll("\\p{Cntrl}", " ").strip();
                if (label.length() > 60) {
                    int end = Character.isHighSurrogate(label.charAt(58)) ? 58 : 59;
                    label = label.substring(0, end) + "…";
                }
                for (int n = 2; !labels.add(label.toLowerCase(Locale.ROOT)); n++) {
                    label = prefix + " (" + n + ")";
                }
                placement = new QrPlacement(event, label, booth.boothId(), source);
                entityManager.persist(placement);
            }
            issued.add(code(placement));
        }
        return issued;
    }

    private Code code(QrPlacement placement) {
        var event = placement.getEvent();
        return new Code(placement.destination(), placement.getCode(), event.getId(), event.getTitle(),
                placement.source());
    }
}
