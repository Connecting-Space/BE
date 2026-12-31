package CS.back.domain.qr;

import CS.back.global.exception.ApiException;
import CS.back.global.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class QrPositionService {
    private final QrPlacementRepository placements;

    public record Point(Double x, Double y) {}

    public Point place(Long eventId, String code, Point point) {
        if (point == null || !valid(point.x()) || !valid(point.y())) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "배치도 위의 위치를 선택해 주세요.");
        }
        placement(eventId, code).position(point.x(), point.y());
        return point;
    }

    public void clear(Long eventId, String code) {
        placement(eventId, code).position(null, null);
    }

    private QrPlacement placement(Long eventId, String code) {
        return placements.findByCodeAndEventId(code, eventId)
                .filter(qr -> !qr.getEvent().isDeleted() && qr.source() == QrSource.LOCATION)
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "행사에 등록된 QR을 확인해 주세요."));
    }

    private static boolean valid(Double coordinate) {
        return coordinate != null && Double.isFinite(coordinate) && Math.abs(coordinate) <= 10_000_000;
    }
}
