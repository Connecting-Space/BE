package CS.back.domain.map.util;

import CS.back.domain.booth.entity.Booth;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.util.StringUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReactFlowMapLayoutPatcher {

    private final ObjectMapper objectMapper;

    /**
     * React Flow 형식 mapJson에서 id가 slotId인 부스 노드에 실제 부스 정보를 반영합니다.
     */
    public String patchBoothSlotNode(String mapJson, String slotId, Booth booth) {
        if (mapJson == null || mapJson.isBlank() || slotId == null || slotId.isBlank() || booth == null) {
            return mapJson;
        }
        String slotKey = slotId.trim();
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            if (root.isTextual()) {
                root = objectMapper.readTree(root.asText());
            }
            ArrayNode nodes = findNodesArray(root);
            if (nodes == null) {
                return mapJson;
            }
            boolean updated = false;
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                if (!slotKey.equals(n.path("id").asText().trim())) {
                    continue;
                }
                ObjectNode node = (ObjectNode) n;
                ObjectNode data = node.with("data");
                String boothIdStr = booth.getId().toString();
                data.put("linkedBoothId", boothIdStr);
                data.put("boothId", boothIdStr);
                data.remove("slotAssignedMemberName");
                data.put("isPlaceholder", false);
                String label =
                        booth.getName() != null && !booth.getName().isBlank()
                                ? booth.getName()
                                : (booth.getTitle() != null ? booth.getTitle() : boothIdStr);
                data.put("label", label);
                if (booth.getCategory() != null) {
                    data.put("category", booth.getCategory());
                }
                if (booth.getTitle() != null) {
                    data.put("title", booth.getTitle());
                }
                updated = true;
                break;
            }
            if (!updated) {
                return mapJson;
            }
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            return mapJson;
        }
    }

    /**
     * 승인·칸 배정만 된 상태(실제 부스 엔티티 연결 전)에서 슬롯 노드에 회원 표시를 반영합니다.
     * 프론트는 {@code slotAssignedMemberName}으로 빈 칸이 아님을 판별합니다.
     */
    public String patchBoothSlotNodeForMemberAssignment(String mapJson, String slotId, String memberDisplayName) {
        if (mapJson == null || mapJson.isBlank() || slotId == null || slotId.isBlank()) {
            return mapJson;
        }
        String slotKey = slotId.trim();
        String label = StringUtils.hasText(memberDisplayName) ? memberDisplayName.trim() : "배정됨";
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            if (root.isTextual()) {
                root = objectMapper.readTree(root.asText());
            }
            ArrayNode nodes = findNodesArray(root);
            if (nodes == null) {
                return mapJson;
            }
            boolean updated = false;
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                if (!slotKey.equals(n.path("id").asText().trim())) {
                    continue;
                }
                ObjectNode node = (ObjectNode) n;
                ObjectNode data = node.with("data");
                data.remove("linkedBoothId");
                data.put("boothId", slotKey);
                data.put("isPlaceholder", false);
                data.put("slotAssignedMemberName", label);
                data.put("label", label);
                data.put("title", label);
                updated = true;
                break;
            }
            if (!updated) {
                return mapJson;
            }
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            return mapJson;
        }
    }

    /**
     * 슬롯 id로 비우고, 맵에 남은 동일 {@code linkedBoothId} 노드가 있으면 추가로 비웁니다.
     * (DB의 slotId와 React 노드 id 불일치 시에도 부스가 배치도에서 사라지도록)
     */
    public String clearBoothSlotForAssignment(String mapJson, String slotId, String linkedBoothId) {
        String next = clearBoothSlotNode(mapJson, slotId);
        if (StringUtils.hasText(linkedBoothId)) {
            next = clearBoothNodesByLinkedBoothId(next, linkedBoothId.trim());
        }
        return next;
    }

    /**
     * {@code data.linkedBoothId}가 일치하는 부스 노드를 모두 빈 부스 상태로 되돌립니다.
     */
    public String clearBoothNodesByLinkedBoothId(String mapJson, String linkedBoothId) {
        if (mapJson == null || mapJson.isBlank() || linkedBoothId == null || linkedBoothId.isBlank()) {
            return mapJson;
        }
        String trimmed = linkedBoothId.trim();
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            if (root.isTextual()) {
                root = objectMapper.readTree(root.asText());
            }
            ArrayNode nodes = findNodesArray(root);
            if (nodes == null) {
                return mapJson;
            }
            Set<String> nodeIds = new LinkedHashSet<>();
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                String lid = n.path("data").path("linkedBoothId").asText("");
                if (trimmed.equals(lid)) {
                    String nid = n.path("id").asText("");
                    if (StringUtils.hasText(nid)) {
                        nodeIds.add(nid);
                    }
                }
            }
            if (nodeIds.isEmpty()) {
                return mapJson;
            }
            String result = mapJson;
            for (String nid : nodeIds) {
                result = clearBoothSlotNode(result, nid);
            }
            return result;
        } catch (Exception e) {
            return mapJson;
        }
    }

    /**
     * BOOTH_OWNER 역할 제거 등으로 배정이 사라질 때, 해당 슬롯·연결 부스 표현 노드를 맵에서 삭제합니다.
     * (빈 칸으로 되돌리는 것이 아니라 nodes/edges에서 제거)
     */
    public String removeBoothSlotNodesForAssignment(String mapJson, String slotId, String linkedBoothId) {
        if (mapJson == null || mapJson.isBlank() || slotId == null || slotId.isBlank()) {
            return mapJson;
        }
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            if (root.isTextual()) {
                root = objectMapper.readTree(root.asText());
            }
            if (!root.isObject()) {
                return mapJson;
            }
            ArrayNode nodes = findNodesArray(root);
            if (nodes == null) {
                return mapJson;
            }

            Set<String> removeIds = new LinkedHashSet<>();
            String slotKey = slotId.trim();
            removeIds.add(slotKey);
            if (StringUtils.hasText(linkedBoothId)) {
                String lb = linkedBoothId.trim();
                removeIds.add(lb);
                for (int i = 0; i < nodes.size(); i++) {
                    JsonNode n = nodes.get(i);
                    if (!"booth".equals(n.path("type").asText())) {
                        continue;
                    }
                    String lid = n.path("data").path("linkedBoothId").asText("");
                    if (lb.equals(lid)) {
                        String nid = n.path("id").asText("");
                        if (StringUtils.hasText(nid)) {
                            removeIds.add(nid.trim());
                        }
                    }
                }
            }

            ArrayNode newNodes = objectMapper.createArrayNode();
            boolean anyRemoved = false;
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                String nid = n.path("id").asText("").trim();
                if (removeIds.contains(nid)) {
                    anyRemoved = true;
                    continue;
                }
                newNodes.add(n);
            }
            if (!anyRemoved) {
                return mapJson;
            }

            ObjectNode rootObj = (ObjectNode) root;
            replaceNodesArray(rootObj, newNodes);

            ArrayNode edges = findEdgesArray(rootObj);
            if (edges != null && edges.size() > 0) {
                ArrayNode newEdges = objectMapper.createArrayNode();
                for (int i = 0; i < edges.size(); i++) {
                    JsonNode e = edges.get(i);
                    String src = e.path("source").asText("").trim();
                    String tgt = e.path("target").asText("").trim();
                    if (removeIds.contains(src) || removeIds.contains(tgt)) {
                        continue;
                    }
                    newEdges.add(e);
                }
                replaceEdgesArray(rootObj, newEdges);
            }

            return objectMapper.writeValueAsString(rootObj);
        } catch (Exception e) {
            return mapJson;
        }
    }

    /**
     * React Flow mapJson에서 해당 slotId 노드를 빈 부스(placeholder) 상태로 되돌립니다.
     */
    public String clearBoothSlotNode(String mapJson, String slotId) {
        if (mapJson == null || mapJson.isBlank() || slotId == null || slotId.isBlank()) {
            return mapJson;
        }
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            if (root.isTextual()) {
                root = objectMapper.readTree(root.asText());
            }
            ArrayNode nodes = findNodesArray(root);
            if (nodes == null) {
                return mapJson;
            }
            boolean updated = false;
            String slotKey = slotId.trim();
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                if (!slotKey.equals(n.path("id").asText().trim())) {
                    continue;
                }
                ObjectNode node = (ObjectNode) n;
                ObjectNode data = node.with("data");
                data.remove("linkedBoothId");
                data.remove("slotAssignedMemberName");
                data.put("boothId", slotKey);
                data.put("isPlaceholder", true);
                data.put("label", "빈 부스");
                data.put("title", "빈 부스");
                updated = true;
                break;
            }
            if (!updated) {
                return mapJson;
            }
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            return mapJson;
        }
    }

    private ArrayNode findNodesArray(JsonNode root) {
        if (root.has("nodes") && root.get("nodes").isArray()) {
            return (ArrayNode) root.get("nodes");
        }
        if (root.has("layout") && root.get("layout").has("nodes") && root.get("layout").get("nodes").isArray()) {
            return (ArrayNode) root.get("layout").get("nodes");
        }
        return null;
    }

    private ArrayNode findEdgesArray(JsonNode root) {
        if (root.has("edges") && root.get("edges").isArray()) {
            return (ArrayNode) root.get("edges");
        }
        if (root.has("layout") && root.get("layout").has("edges") && root.get("layout").get("edges").isArray()) {
            return (ArrayNode) root.get("layout").get("edges");
        }
        return null;
    }

    private void replaceNodesArray(ObjectNode root, ArrayNode newNodes) {
        if (root.has("nodes")) {
            root.set("nodes", newNodes);
            return;
        }
        if (root.has("layout") && root.get("layout").isObject()) {
            ((ObjectNode) root.get("layout")).set("nodes", newNodes);
        }
    }

    private void replaceEdgesArray(ObjectNode root, ArrayNode newEdges) {
        if (root.has("edges")) {
            root.set("edges", newEdges);
            return;
        }
        if (root.has("layout") && root.get("layout").isObject()) {
            ((ObjectNode) root.get("layout")).set("edges", newEdges);
        }
    }

    /**
     * React Flow mapJson에서 맵에 올라간 실제 DB 부스 id를 수집합니다.
     * 프론트 {@code collectPlacedBoothIdsFromLayoutNodes}·레거시 booths 배열과 동일한 규칙입니다.
     */
    public Set<Long> collectPlacedBoothIdsFromMapJson(String mapJson) {
        if (mapJson == null || mapJson.isBlank()) {
            return Collections.emptySet();
        }
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            for (int i = 0; i < 2 && root != null && root.isTextual(); i++) {
                root = objectMapper.readTree(root.asText());
            }
            Set<Long> ids = new LinkedHashSet<>();
            collectPlacedBoothIdsFromRoot(root, ids);
            JsonNode wrappedMapJson = root.path("mapJson");
            if (wrappedMapJson.isTextual() && StringUtils.hasText(wrappedMapJson.asText())) {
                JsonNode wrappedRoot = objectMapper.readTree(wrappedMapJson.asText());
                collectPlacedBoothIdsFromRoot(wrappedRoot, ids);
            }
            return ids;
        } catch (Exception e) {
            return Collections.emptySet();
        }
    }

    private void collectPlacedBoothIdsFromRoot(JsonNode root, Set<Long> ids) {
        if (root == null || root.isMissingNode()) {
            return;
        }
        ArrayNode nodes = findNodesArray(root);
        if (nodes != null) {
            for (int i = 0; i < nodes.size(); i++) {
                collectPlacedBoothIdsFromNode(nodes.get(i), ids);
            }
        }
        ArrayNode legacyBooths = findLegacyBoothsArray(root);
        if (legacyBooths != null) {
            for (int i = 0; i < legacyBooths.size(); i++) {
                addParsedBoothId(ids, legacyBooths.get(i).path("linkedBoothId").asText(""));
            }
        }
    }

    private void collectPlacedBoothIdsFromNode(JsonNode node, Set<Long> ids) {
        if (!"booth".equals(node.path("type").asText(""))) {
            return;
        }
        String nodeId = node.path("id").asText("").trim();
        JsonNode data = node.path("data");
        if (isSlotLikeBoothLayoutNodeId(nodeId)) {
            addParsedBoothId(ids, data.path("linkedBoothId").asText(""));
            String boothId = data.path("boothId").asText("").trim();
            if (isRealBoothIdToken(boothId) && !boothId.equals(nodeId)) {
                addParsedBoothId(ids, boothId);
            }
            return;
        }
        if (!data.path("isPlaceholder").asBoolean(false)) {
            addParsedBoothId(ids, nodeId);
        }
        addParsedBoothId(ids, data.path("linkedBoothId").asText(""));
        String boothId = data.path("boothId").asText("").trim();
        if (isRealBoothIdToken(boothId) && !boothId.equals(nodeId)) {
            addParsedBoothId(ids, boothId);
        }
    }

    private boolean isSlotLikeBoothLayoutNodeId(String id) {
        if (!StringUtils.hasText(id)) {
            return false;
        }
        String trimmed = id.trim();
        return trimmed.startsWith("slot-") || trimmed.startsWith("slot_");
    }

    private boolean isRealBoothIdToken(String token) {
        if (!StringUtils.hasText(token)) {
            return false;
        }
        String trimmed = token.trim();
        return !trimmed.startsWith("slot-") && !trimmed.startsWith("slot_");
    }

    private void addParsedBoothId(Set<Long> ids, String raw) {
        if (!isRealBoothIdToken(raw)) {
            return;
        }
        try {
            ids.add(Long.parseLong(raw.trim()));
        } catch (NumberFormatException ignored) {
            // ignore non-numeric layout tokens
        }
    }

    /**
     * React Flow mapJson에서 slotId 노드의 data.category 값을 읽습니다.
     */
    public String findBoothSlotCategory(String mapJson, String slotId) {
        if (mapJson == null || mapJson.isBlank() || slotId == null || slotId.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(mapJson);
            // 문자열로 한 번 더 감싸 저장된 케이스까지 최대 2회 언랩
            for (int i = 0; i < 2 && root != null && root.isTextual(); i++) {
                root = objectMapper.readTree(root.asText());
            }
            String slotKey = slotId.trim();
            String category = findCategoryFromRoot(root, slotKey);
            if (StringUtils.hasText(category)) {
                return category.trim();
            }

            // wrapper 구조: { eventId, mapJson: "{...reactflow...}" } 지원
            JsonNode wrappedMapJson = root.path("mapJson");
            if (wrappedMapJson.isTextual() && StringUtils.hasText(wrappedMapJson.asText())) {
                JsonNode wrappedRoot = objectMapper.readTree(wrappedMapJson.asText());
                category = findCategoryFromRoot(wrappedRoot, slotKey);
                if (StringUtils.hasText(category)) {
                    return category.trim();
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private String findCategoryFromRoot(JsonNode root, String slotKey) {
        ArrayNode nodes = findNodesArray(root);
        if (nodes != null) {
            for (int i = 0; i < nodes.size(); i++) {
                JsonNode n = nodes.get(i);
                if (!isSameSlotNode(slotKey, n)) {
                    continue;
                }
                String category = extractCategoryFromNode(n);
                if (StringUtils.hasText(category)) {
                    return category.trim();
                }
                break;
            }
        }

        ArrayNode legacyBooths = findLegacyBoothsArray(root);
        if (legacyBooths != null) {
            for (int i = 0; i < legacyBooths.size(); i++) {
                JsonNode booth = legacyBooths.get(i);
                if (!isSameSlotLegacy(slotKey, booth)) {
                    continue;
                }
                String category = extractCategoryFromLegacyBooth(booth);
                if (StringUtils.hasText(category)) {
                    return category.trim();
                }
                break;
            }
        }

        return null;
    }

    private ArrayNode findLegacyBoothsArray(JsonNode root) {
        if (root.has("booths") && root.get("booths").isArray()) {
            return (ArrayNode) root.get("booths");
        }
        if (root.has("layout") && root.get("layout").has("booths") && root.get("layout").get("booths").isArray()) {
            return (ArrayNode) root.get("layout").get("booths");
        }
        return null;
    }

    private boolean isSameSlotNode(String slotKey, JsonNode node) {
        String id = node.path("id").asText("").trim();
        if (slotKey.equals(id)) {
            return true;
        }
        String dataBoothId = node.path("data").path("boothId").asText("").trim();
        return slotKey.equals(dataBoothId);
    }

    private boolean isSameSlotLegacy(String slotKey, JsonNode booth) {
        String id = booth.path("id").asText("").trim();
        if (slotKey.equals(id)) {
            return true;
        }
        String boothId = booth.path("boothId").asText("").trim();
        return slotKey.equals(boothId);
    }

    private String extractCategoryFromNode(JsonNode node) {
        String fromData = node.path("data").path("category").asText(null);
        if (StringUtils.hasText(fromData)) {
            return fromData;
        }
        String fromCustomData = node.path("customData").path("category").asText(null);
        if (StringUtils.hasText(fromCustomData)) {
            return fromCustomData;
        }
        String fromNode = node.path("category").asText(null);
        return StringUtils.hasText(fromNode) ? fromNode : null;
    }

    private String extractCategoryFromLegacyBooth(JsonNode booth) {
        String fromCategory = booth.path("category").asText(null);
        if (StringUtils.hasText(fromCategory)) {
            return fromCategory;
        }
        String fromCustomData = booth.path("customData").path("category").asText(null);
        return StringUtils.hasText(fromCustomData) ? fromCustomData : null;
    }
}
