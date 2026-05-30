package CS.back.global.util;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** API JSON용 시각 — DB LocalDateTime(UTC 벽시계)을 ISO-8601 offset 포함 문자열로 직렬화 */
public final class ApiDateTimeFormat {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private ApiDateTimeFormat() {}

    public static String format(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atOffset(ZoneOffset.UTC).format(FORMATTER);
    }
}
