package org.delcom.ifs25056springboot.adapter.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.delcom.ifs25056springboot.domain.exception.AiServiceException;

final class Json {
    private Json() {
    }

    static String write(ObjectMapper mapper, Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new AiServiceException("Gagal membentuk permintaan layanan AI", exception);
        }
    }

    static JsonNode parse(ObjectMapper mapper, String value) {
        if (value == null || value.isBlank()) {
            throw new AiServiceException("Respons layanan AI kosong");
        }
        try {
            return mapper.readTree(value);
        } catch (JsonProcessingException exception) {
            throw new AiServiceException("Respons layanan AI bukan JSON yang valid", exception);
        }
    }

    static String requiredText(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || !node.isTextual() || node.asText().isBlank()) {
            throw new AiServiceException("Respons layanan AI tidak memiliki field teks " + field);
        }
        return node.asText();
    }
}
