package CS.back.domain.booth.util;

import lombok.experimental.UtilityClass;

@UtilityClass
public class BoothListDescriptionUtil {

    private static final int MAX_EXCERPT_LENGTH = 280;

    /** HTML 태그 제거 후 목록용 짧은 요약. */
    public static String excerptForList(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String plain = raw.replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (plain.length() <= MAX_EXCERPT_LENGTH) {
            return plain;
        }
        return plain.substring(0, MAX_EXCERPT_LENGTH).trim() + "…";
    }
}
