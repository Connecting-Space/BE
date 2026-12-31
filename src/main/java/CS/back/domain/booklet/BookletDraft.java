package CS.back.domain.booklet;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/** Missing values inherit the current source. Empty strings and false are explicit edits. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookletDraft(@Size(max = 255) String title, @Size(max = 10_000) String intro,
                           @NotNull List<@NotNull @Valid Entry> entries) {
    // Accept only the documented JSON types. Jackson otherwise truncates fractional
    // IDs and turns numeric text fields and string-valued booleans into valid input.
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static BookletDraft fromJson(JsonNode body) {
        var entries = body.path("entries");
        if (!entries.isArray()) throw new IllegalArgumentException("작품집 항목 목록을 확인해 주세요.");
        var parsed = new ArrayList<Entry>();
        for (var entry : entries) parsed.add(Entry.fromJson(entry));
        return new BookletDraft(text(body, "title"), text(body, "intro"), parsed);
    }

    private static String text(JsonNode obj, String field) {
        var value = obj.path(field);
        if (obj.hasNonNull(field) && !value.isTextual()) {
            throw new IllegalArgumentException("작품집 항목은 문자열로 입력해 주세요.");
        }
        return value.textValue();
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Entry(@NotNull @Positive Long boothId, @Size(max = 255) String zone,
                        @Size(max = 255) String team, @Size(max = 255) String code,
                        @Size(max = 255) String title, @Size(max = 2_000) String members,
                        @Size(max = 255) String advisor, @Size(max = 20_000) String summary,
                        @Size(max = 255) String award, Boolean hidden) {
        private static Entry fromJson(JsonNode entry) {
            var id = entry.path("boothId");
            var hidden = entry.path("hidden");
            if (!id.isIntegralNumber() || !id.canConvertToLong()
                    || (entry.hasNonNull("hidden") && !hidden.isBoolean())) {
                throw new IllegalArgumentException("부스 ID와 숨김 설정 형식을 확인해 주세요.");
            }
            return new Entry(id.longValue(), text(entry, "zone"), text(entry, "team"), text(entry, "code"),
                    text(entry, "title"), text(entry, "members"), text(entry, "advisor"),
                    text(entry, "summary"), text(entry, "award"), hidden.isBoolean() ? hidden.booleanValue() : null);
        }
    }
}
