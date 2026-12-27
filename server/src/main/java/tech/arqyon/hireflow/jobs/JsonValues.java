package tech.arqyon.hireflow.jobs;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Converts between API JSON values and jsonb column text. */
final class JsonValues {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private JsonValues() {
    }

    static String toText(JsonNode node) {
        return node == null || node.isNull()
            ? null : MAPPER.writeValueAsString(node);
    }

    static JsonNode toNode(String text) {
        return text == null ? null : MAPPER.readTree(text);
    }
}
