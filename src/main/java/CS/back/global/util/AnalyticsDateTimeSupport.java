package CS.back.global.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * analytics_log 등 DB {@link LocalDateTime}은 UTC 벽시계로 저장·조회됩니다.
 * ({@link ApiDateTimeFormat}과 동일한 해석)
 * 대시보드·백오피스 집계는 KST 달력·시각 기준으로 변환합니다.
 */
public final class AnalyticsDateTimeSupport {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");
    public static final ZoneId UTC = ZoneOffset.UTC;

    /** MySQL native 집계: UTC DATETIME → KST 날짜 */
    public static final String SQL_KST_DAY_EXPR =
            "DATE(CONVERT_TZ(l.created_at, '+00:00', '+09:00'))";

    private AnalyticsDateTimeSupport() {}

    public static LocalDate todayKst() {
        return LocalDate.now(KST);
    }

    public static ZonedDateTime toKst(LocalDateTime storedUtc) {
        return storedUtc.atZone(UTC).withZoneSameInstant(KST);
    }

    public static int kstHour(LocalDateTime storedUtc) {
        return toKst(storedUtc).getHour();
    }

    public static LocalDate kstDate(LocalDateTime storedUtc) {
        return toKst(storedUtc).toLocalDate();
    }

    public static LocalDate kstWeekStart(LocalDate kstDate) {
        return kstDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static LocalDate kstWeekStart(LocalDateTime storedUtc) {
        return kstWeekStart(kstDate(storedUtc));
    }

    /** KST 기준 최근 days일(오늘 포함) 구간의 DB 조회 시작 시각(UTC 벽시계) */
    public static LocalDateTime sinceKstDaysUtc(int days) {
        LocalDate startKst = todayKst().minusDays(days - 1L);
        return startKst.atStartOfDay(KST).withZoneSameInstant(UTC).toLocalDateTime();
    }

    /** KST 날짜 하루 [00:00, 다음날 00:00) → DB 조회용 UTC LocalDateTime 구간 */
    public static KstDayUtcRange kstDayToUtcRange(LocalDate kstDate) {
        LocalDateTime since =
                kstDate.atStartOfDay(KST).withZoneSameInstant(UTC).toLocalDateTime();
        LocalDateTime until =
                kstDate.plusDays(1).atStartOfDay(KST).withZoneSameInstant(UTC).toLocalDateTime();
        return new KstDayUtcRange(since, until);
    }

    public record KstDayUtcRange(LocalDateTime sinceInclusive, LocalDateTime untilExclusive) {}
}
