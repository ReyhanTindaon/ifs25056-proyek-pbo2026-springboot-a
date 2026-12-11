package org.delcom.ifs25056springboot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25056springboot.adapter.ai.OpenAiFairnessService;
import org.delcom.ifs25056springboot.domain.exception.AiServiceException;
import org.delcom.ifs25056springboot.domain.service.AiExplanation;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiFairnessServiceTests {
    private static final String VALID_RESPONSE = """
            {"choices":[{"message":{"content":"{\\"explanation\\":\\"Penjelasan hasil\\",\\"suggestions\\":\\"Tinjau data\\"}"}}]}
            """;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void sendsDeterministicFindingsAndExitNumbersAndParsesJsonText() throws Exception {
        try (StubServer server = new StubServer(200, VALID_RESPONSE)) {
            OpenAiFairnessService service = service(server.url(), mapper);
            AiExplanation findingExplanation = service.explainFindings(List.of(
                    new FairnessAnalyzer.Finding(FairnessAnalyzer.Severity.WARNING, "DUPLICATE_ENTRY", 5, 12,
                            "Entri ini duplikat.")), 92);
            AiExplanation exitExplanation = service.explainExit(simulation());

            assertEquals("Penjelasan hasil", findingExplanation.explanation());
            assertEquals("Tinjau data", findingExplanation.suggestions());
            assertEquals(findingExplanation, exitExplanation);
            assertEquals(2, server.requests.size());
            JsonNode findingRequest = mapper.readTree(server.requests.get(0));
            String findingPrompt = findingRequest.path("messages").path(1).path("content").asText();
            assertEquals("test-model", findingRequest.path("model").asText());
            assertEquals("json_object", findingRequest.path("response_format").path("type").asText());
            assertTrue(findingRequest.path("messages").path(0).path("content").asText().contains("Dilarang menghitung ulang"));
            assertTrue(findingPrompt.contains("Skor: 92/100"));
            assertTrue(findingPrompt.contains("contributionId=12"));
            assertTrue(server.authorizationHeaders.stream().allMatch(header -> header.equals("Bearer test-key")));

            JsonNode exitRequest = mapper.readTree(server.requests.get(1));
            String exitPrompt = exitRequest.path("messages").path(1).path("content").asText();
            assertTrue(exitPrompt.contains("Nilai keluar: 50.00"));
            assertTrue(exitPrompt.contains("cashPayment=25.00"));
            assertTrue(exitPrompt.contains("percent=100.00"));
        }
    }

    @Test
    void rejectsHttpFailuresIncludingSuccessfulNon200Statuses() throws Exception {
        try (StubServer server = new StubServer(500, "upstream error")) {
            assertThrows(AiServiceException.class, () -> service(server.url(), mapper)
                    .explainFindings(List.of(), 100));
        }
        try (StubServer server = new StubServer(201, VALID_RESPONSE)) {
            assertThrows(AiServiceException.class, () -> service(server.url(), mapper)
                    .explainExit(simulation()));
        }
    }

    @Test
    void rejectsMalformedOuterAndInnerJsonAndMissingOrBlankFields() throws Exception {
        assertThrows(AiServiceException.class, () -> call("not-json"));
        assertThrows(AiServiceException.class, () -> call(
                "{\"choices\":[{\"message\":{\"content\":\"not-json\"}}]}"));
        assertThrows(AiServiceException.class, () -> call(
                "{\"choices\":[{\"message\":{\"content\":\"{\\\"explanation\\\":\\\"only one\\\"}\"}}]}"));
        assertThrows(AiServiceException.class, () -> call(
                "{\"choices\":[{\"message\":{\"content\":\"{\\\"explanation\\\":\\\" \\\",\\\"suggestions\\\":\\\"present\\\"}\"}}]}"));
        assertThrows(AiServiceException.class, () -> call("{\"choices\":[]}"));
    }

    @Test
    void reportsConnectionFailureAndInvalidServiceInputs() throws Exception {
        StubServer server = new StubServer(200, VALID_RESPONSE);
        String url = server.url();
        server.close();
        assertThrows(AiServiceException.class, () -> service(url, mapper).explainExit(simulation()));

        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(null, mapper, "http://localhost", "key", "model"));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(RestClient.builder().build(), null, "http://localhost", "key", "model"));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(RestClient.builder().build(), mapper, null, "key", "model"));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(RestClient.builder().build(), mapper, " ", "key", "model"));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(RestClient.builder().build(), mapper, "http://localhost", null, "model"));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenAiFairnessService(RestClient.builder().build(), mapper, "http://localhost", "key", ""));
        OpenAiFairnessService service = service("http://localhost", mapper);
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(null, 20));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(List.of(), -1));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(List.of(), 101));
        assertThrows(IllegalArgumentException.class, () -> service.explainFindings(
                java.util.Arrays.asList((FairnessAnalyzer.Finding) null), 50));
        assertThrows(IllegalArgumentException.class, () -> service.explainExit(null));
    }

    private AiExplanation call(String responseBody) throws Exception {
        try (StubServer server = new StubServer(200, responseBody)) {
            return service(server.url(), mapper).explainFindings(List.of(), 100);
        }
    }

    private static OpenAiFairnessService service(String endpoint, ObjectMapper mapper) {
        return new OpenAiFairnessService(RestClient.builder().build(), mapper, endpoint, "test-key", "test-model");
    }

    private static ExitSimulator.SimulationResult simulation() {
        ExitSimulator.ScenarioResult scenario = new ExitSimulator.ScenarioResult(
                ExitSimulator.Scheme.HYBRID,
                List.of(new ExitSimulator.MemberShare(1, "Ayu", new java.math.BigDecimal("100.00"))),
                new java.math.BigDecimal("25.00"), new java.math.BigDecimal("15.00"), true);
        return new ExitSimulator.SimulationResult(12, new java.math.BigDecimal("0.5000000000"),
                new java.math.BigDecimal("100.00"), new java.math.BigDecimal("60.00"),
                new java.math.BigDecimal("10.00"), new java.math.BigDecimal("50.00"),
                List.of(scenario), ExitSimulator.Scheme.HYBRID, List.of("Kas tersedia mencukupi."));
    }

    private static final class StubServer implements AutoCloseable {
        private final HttpServer server;
        private final String responseBody;
        private final int status;
        private final List<String> requests = new CopyOnWriteArrayList<>();
        private final List<String> authorizationHeaders = new CopyOnWriteArrayList<>();

        private StubServer(int status, String responseBody) throws IOException {
            this.status = status;
            this.responseBody = responseBody;
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/chat", this::respond);
            server.start();
        }

        private String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/chat";
        }

        private void respond(HttpExchange exchange) throws IOException {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorizationHeaders.add(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
