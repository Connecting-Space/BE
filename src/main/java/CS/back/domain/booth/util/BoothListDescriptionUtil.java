package CS.back.domain.booth.util;

import lombok.experimental.UtilityClass;

@UtilityClass
public class BoothListDescriptionUtil {

    private static final int MAX_EXCERPT_LENGTH = 280;

    /** HTML 태그 제거 후 공백 정규화. */
    public static String toPlainText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return raw.replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** 목록 통합 검색용 — name·title·teamNumber·description 전체 plain text. */
    public static String buildSearchText(String name, String title, String teamNumber, String description) {
        StringBuilder builder = new StringBuilder();
        appendToken(builder, name);
        appendToken(builder, title);
        appendToken(builder, teamNumber);
        appendToken(builder, toPlainText(description));
        return builder.toString().trim();
    }

    private static void appendToken(StringBuilder builder, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(value.trim());
    }

    /** HTML 태그 제거 후 목록용 짧은 요약. */
    public static String excerptForList(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String plain = toPlainText(raw);
        if (plain.length() <= MAX_EXCERPT_LENGTH) {
            return plain;
        }
        return plain.substring(0, MAX_EXCERPT_LENGTH).trim() + "…";
    }
}
