package org.delcom.ifs25056springboot.adapter.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import org.delcom.ifs25056springboot.domain.exception.AiServiceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class JsonAiTests {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void writesAndReadsJsonWithRequiredText() {
        String value = Json.write(mapper, java.util.Map.of("answer", "ready"));
        JsonNode node = Json.parse(mapper, value);

        assertEquals("ready", Json.requiredText(node.get("answer"), "answer"));
    }

    @Test
    void rejectsInvalidJsonAndMissingOrNonTextValues() {
        assertThrows(AiServiceException.class, () -> Json.parse(mapper, null));
        assertThrows(AiServiceException.class, () -> Json.parse(mapper, " "));
        assertThrows(AiServiceException.class, () -> Json.parse(mapper, "{"));
        JsonNode node = Json.parse(mapper, "{\"answer\":3,\"blank\":\" \"}");
        assertThrows(AiServiceException.class, () -> Json.requiredText(null, "answer"));
        assertThrows(AiServiceException.class, () -> Json.requiredText(MissingNode.getInstance(), "missing"));
        assertThrows(AiServiceException.class, () -> Json.requiredText(node.get("missing"), "missing"));
        assertThrows(AiServiceException.class, () -> Json.requiredText(node.get("answer"), "answer"));
        assertThrows(AiServiceException.class, () -> Json.requiredText(node.get("blank"), "blank"));
        assertThrows(AiServiceException.class, () -> Json.write(mapper, new Object()));
    }

    @Test
    void utilityConstructorsAreAvailableOnlyForInternalUse() throws Exception {
        var jsonConstructor = Json.class.getDeclaredConstructor();
        jsonConstructor.setAccessible(true);
        assertNotNull(jsonConstructor.newInstance());

        var promptsClass = Class.forName("org.delcom.ifs25056springboot.adapter.ai.Prompts");
        var promptsConstructor = promptsClass.getDeclaredConstructor();
        promptsConstructor.setAccessible(true);
        assertNotNull(promptsConstructor.newInstance());
    }
}
