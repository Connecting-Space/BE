package CS.back.domain.analytics.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import lombok.experimental.UtilityClass;

/**
 * analytics_log 등 DB {@link LocalDateTime}은 UTC 벽시계로 저장·조회됩니다.
 * ({@link CS.back.global.util.ApiDateTimeFormat}과 동일한 해석)
 * KST 기준 집계·표시 시 이 유틸로 변환합니다.
 */
@UtilityClass
class AnalyticsDateTimeSupport {

    static final ZoneId KST = ZoneId.of("Asia/Seoul");
    static final ZoneId UTC = ZoneOffset.UTC;

    static LocalDate todayKst() {
        return LocalDate.now(KST);
    }

    static ZonedDateTime toKst(LocalDateTime storedUtc) {
        return storedUtc.atZone(UTC).withZoneSameInstant(KST);
    }

    static int kstHour(LocalDateTime storedUtc) {
        return toKst(storedUtc).getHour();
    }

    static LocalDate kstDate(LocalDateTime storedUtc) {
        return toKst(storedUtc).toLocalDate();
    }

    /** KST 날짜 하루 [00:00, 다음날 00:00) → DB 조회용 UTC LocalDateTime 구간 */
    static KstDayUtcRange kstDayToUtcRange(LocalDate kstDate) {
        LocalDateTime since =
                kstDate.atStartOfDay(KST).withZoneSameInstant(UTC).toLocalDateTime();
        LocalDateTime until =
                kstDate.plusDays(1).atStartOfDay(KST).withZoneSameInstant(UTC).toLocalDateTime();
        return new KstDayUtcRange(since, until);
    }

    record KstDayUtcRange(LocalDateTime sinceInclusive, LocalDateTime untilExclusive) {}
}
