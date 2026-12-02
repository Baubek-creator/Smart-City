package kz.almaty.smartcity.ai.infrastructure;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import kz.almaty.smartcity.shared.config.AppAiProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiResponsesClientTest {
    private final ObjectMapper mapper = new tools.jackson.databind.json.JsonMapper();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void openAiResponsesUsesServerSideBearerKeyDisablesStorageAndParsesOutput() throws Exception {
        AtomicReference<String> sentKey = new AtomicReference<>();
        AtomicReference<JsonNode> sentJson = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/responses", exchange -> {
            sentKey.set(exchange.getRequestHeaders().getFirst("Authorization"));
            sentJson.set(mapper.readTree(exchange.getRequestBody()));
            byte[] json = ("{\"status\":\"completed\",\"output\":[{\"type\":\"reasoning\"},"
                    + "{\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":\"Сәлем!\"}]}]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, json.length);
            try (var response = exchange.getResponseBody()) { response.write(json); }
        });
        server.start();

        AppAiProperties config = new AppAiProperties();
        config.setProvider("openai");
        config.setOpenaiApiKey("test-only-not-real");
        config.setChatModel("gpt-4.1-mini");
        config.setOpenaiBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/responses");
        LlmChatClient client = new LlmChatClient(config, mapper, kz.almaty.smartcity.shared.security.OutboundAllowlist.loopbackForTests());
        var answer = client.completeConversation("Follow system instructions", List.of(
                new LlmChatClient.Turn("user", "Привет"),
                new LlmChatClient.Turn("assistant", "Здравствуйте")), "Сәлем", false);

        assertEquals("Сәлем!", answer.orElseThrow());
        assertEquals("Bearer test-only-not-real", sentKey.get());
        assertFalse(sentJson.get().path("store").asBoolean(true));
        assertEquals("gpt-4.1-mini", sentJson.get().path("model").asText());
        assertEquals("Follow system instructions", sentJson.get().path("instructions").asText());
        assertEquals(3, sentJson.get().path("input").size());
        assertEquals("user", sentJson.get().path("input").get(2).path("role").asText());
    }

    @Test
    void jsonModeRequestsJsonObjectAndFailsClosedForRefusal() throws Exception {
        AtomicReference<JsonNode> sentJson = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/responses", exchange -> {
            sentJson.set(mapper.readTree(exchange.getRequestBody()));
            byte[] json = "{\"status\":\"completed\",\"output\":[{\"type\":\"message\",\"content\":[{\"type\":\"refusal\",\"refusal\":\"No\"}]}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, json.length);
            try (var response = exchange.getResponseBody()) { response.write(json); }
        });
        server.start();
        AppAiProperties config = new AppAiProperties();
        config.setProvider("openai");
        config.setOpenaiApiKey("test-only");
        config.setOpenaiBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/responses");
        LlmChatClient client = new LlmChatClient(config, mapper, kz.almaty.smartcity.shared.security.OutboundAllowlist.loopbackForTests());
        assertTrue(client.complete("Return JSON", "test", true).isEmpty());
        assertEquals("json_object", sentJson.get().path("text").path("format").path("type").asText());
    }

    @Test
    void noCredentialsOrUnknownProviderNeverMakesOutboundRequest() {
        AppAiProperties config = new AppAiProperties();
        LlmChatClient client = new LlmChatClient(config, mapper, kz.almaty.smartcity.shared.security.OutboundAllowlist.loopbackForTests());
        assertFalse(client.isAvailable());
        assertTrue(client.complete("system", "user", false).isEmpty());
        config.setOpenaiApiKey("test");
        config.setProvider("not-a-provider");
        assertFalse(client.isAvailable());
    }
}
