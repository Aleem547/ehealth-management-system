package com.aleem.ehealth.assistant;

import jakarta.validation.Valid;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Map;

// TEMPORARY, for Phase 4 Step 3 only: talks to the models directly, with no documents.
// In Step 5 this is replaced by the real assistant that answers from hospital documents.
@RestController
@RequestMapping("/api/assistant")
@PreAuthorize("hasRole('ADMIN')")
public class AssistantController {

    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;

    // Spring AI auto-configures a ChatClient.Builder and an EmbeddingModel for Ollama
    public AssistantController(ChatClient.Builder chatClientBuilder, EmbeddingModel embeddingModel) {
        this.chatClient = chatClientBuilder.build();
        this.embeddingModel = embeddingModel;
    }

    @PostMapping("/raw")
    public Map<String, String> askWithoutDocuments(@Valid @RequestBody AskRequest request) {
        String answer = chatClient.prompt()
                .system("You are an assistant for a hospital. Keep answers short.")
                .user(request.question())
                .call()
                .content();
        return Map.of("answer", answer);
    }

    @GetMapping("/embedding")
    public Map<String, Object> embed(@RequestParam String text) {
        float[] vector = embeddingModel.embed(text);
        return Map.of(
                "dimensions", vector.length,
                "first5", Arrays.toString(Arrays.copyOf(vector, 5)));
    }
}