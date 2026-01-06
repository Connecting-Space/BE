package CS.back.domain.map.service;

import CS.back.domain.map.dto.MapLayoutDto;
import java.util.Optional;

public interface MapLayoutService {
    MapLayoutDto createOrUpdate(Long operatorMemberId, Long eventId, String mapJson);
    Optional<MapLayoutDto> getByEventId(Long eventId);
    void deleteByEventId(Long operatorMemberId, Long eventId);
}

