package CS.back.domain.qr;

import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.map.entity.MapLayout;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Public booth listing and QR attribution must agree on direct, slot and map links. */
@Component
@RequiredArgsConstructor
public class EventBoothLinks {
    private final BoothRepository boothRepository;
    private final EventBoothSlotAssignmentRepository boothSlotAssignmentRepository;
    private final MapLayoutRepository mapLayoutRepository;
    private final ReactFlowMapLayoutPatcher mapLayoutPatcher;

    public static boolean isPublicEvent(Event event) {
        return !event.isDeleted() && Boolean.TRUE.equals(event.getIsPublic());
    }

    public boolean hasActiveBooth(Event event, Long boothId) {
        if (!isPublicEvent(event) || boothRepository.findById(boothId).filter(b -> !b.isDeleted()).isEmpty()) {
            return false;
        }
        if (boothRepository.existsLinkedEvent(boothId, event.getId())) return true;
        if (boothSlotAssignmentRepository.findLinkedBoothIdsByEvent_Id(event.getId()).contains(boothId)) return true;
        return resolveMapJson(event)
                .map(json -> mapLayoutPatcher.collectPlacedBoothIdsFromMapJson(json).contains(boothId))
                .orElse(false);
    }

    public Set<Long> collectLinkedBoothIds(Event event) {
        Set<Long> boothIdSet = new LinkedHashSet<>();

        boothRepository.findBoothIdsByEventId(event.getId()).stream()
                .filter(id -> id != null)
                .forEach(boothIdSet::add);

        boothSlotAssignmentRepository.findLinkedBoothIdsByEvent_Id(event.getId()).stream()
                .filter(id -> id != null)
                .forEach(boothIdSet::add);

        resolveMapJson(event).ifPresent(mapJson -> boothIdSet.addAll(mapLayoutPatcher.collectPlacedBoothIdsFromMapJson(mapJson)));

        return boothIdSet;
    }

    private Optional<String> resolveMapJson(Event event) {
        return mapLayoutRepository.findByEventId(event.getId())
                .map(MapLayout::getMapJson)
                .filter(json -> json != null && !json.isBlank())
                .or(() -> Optional.ofNullable(event.getMapLayout()).filter(json -> !json.isBlank()));
    }
}
