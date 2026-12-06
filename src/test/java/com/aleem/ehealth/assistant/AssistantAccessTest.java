package com.aleem.ehealth.assistant;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Checks the guards in front of the assistant. None of these requests
// reach the model, so they run without Ollama.
class AssistantAccessTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    private int port;

    private ApiClient api;
    private String adminToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
    }

    @Test
    void askingWithoutATokenIsRejected() {
        Response response = api.post("/assistant/ask", null, Map.of("question", "What are the visiting hours?"));

        assertThat(response.status()).isEqualTo(401);
    }

    @Test
    void aBlankQuestionIsRejectedBeforeReachingTheModel() {
        Response response = api.post("/assistant/ask", adminToken, Map.of("question", "   "));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.body().get("errors").toString()).contains("question");
    }

    @Test
    void anOverlongQuestionIsRejectedBeforeReachingTheModel() {
        Response response = api.post("/assistant/ask", adminToken, Map.of("question", "a".repeat(501)));

        assertThat(response.status()).isEqualTo(400);
    }
}