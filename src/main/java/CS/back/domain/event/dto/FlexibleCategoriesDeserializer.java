package CS.back.domain.event.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code ["A","B"]} 레거시 문자열 배열과 {@code [{"label":"A","color":"#ff0000"}]} 형태를 모두 수용합니다.
 */
public class FlexibleCategoriesDeserializer extends JsonDeserializer<List<EventCategoryDto>> {

    @Override
    public List<EventCategoryDto> deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        JsonNode node = p.getCodec().readTree(p);
        List<EventCategoryDto> out = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return out;
        }
        for (JsonNode item : node) {
            if (item.isTextual()) {
                String t = item.asText("").trim();
                if (!t.isEmpty()) {
                    out.add(new EventCategoryDto(t, null));
                }
            } else if (item.isObject()) {
                String label = item.path("label").asText("").trim();
                if (label.isEmpty()) {
                    continue;
                }
                String color = null;
                if (item.has("color") && !item.get("color").isNull()) {
                    color = item.get("color").asText(null);
                }
                out.add(new EventCategoryDto(label, color));
            }
        }
        return out;
    }
}
