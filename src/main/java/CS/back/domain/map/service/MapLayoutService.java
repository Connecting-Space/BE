package CS.back.domain.map.service;

import CS.back.domain.map.dto.MapLayoutDto;
import java.util.Optional;
import org.springframework.web.multipart.MultipartFile;

public interface MapLayoutService {
    MapLayoutDto createOrUpdate(Long operatorMemberId, Long eventId, String mapJson);
    Optional<MapLayoutDto> getByEventId(Long eventId);
    void deleteByEventId(Long operatorMemberId, Long eventId);
    String uploadLayoutImage(Long operatorMemberId, Long eventId, MultipartFile file);
}

