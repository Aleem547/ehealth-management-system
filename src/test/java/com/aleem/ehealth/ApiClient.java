package com.aleem.ehealth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;
import java.util.Map;

// Sends real HTTP requests to the app under test, like REST Client did by hand.
// It never throws on 4xx/5xx: tests check the status code themselves.
public class ApiClient {

    public record Response(int status, Map<String, Object> body) {

        public String token() {
            return (String) body.get("accessToken");
        }

        public Long number(String field) {
            return ((Number) body.get(field)).longValue();
        }

        // For answers that are a JSON list, like a doctor's schedule
        @SuppressWarnings("unchecked")
        public List<Object> items() {
            return (List<Object>) body.get("items");
        }
    }

    private final RestClient client;

    public ApiClient(int port) {
        this.client = RestClient.builder()
                .baseUrl("http://localhost:" + port + "/api")
                .build();
    }

    public Response get(String path, String token) {
        return client.get()
                .uri(path)
                .headers(headers -> addToken(headers, token))
                .exchange(this::toResponse);
    }

    public Response post(String path, String token, Object body) {
        RestClient.RequestBodySpec request = client.post()
                .uri(path)
                .headers(headers -> addToken(headers, token));
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return request.exchange(this::toResponse);
    }

    public Response login(String email, String password) {
        return post("/auth/login", null, Map.of("email", email, "password", password));
    }

    private static void addToken(HttpHeaders headers, String token) {
        if (token != null) {
            headers.setBearerAuth(token);
        }
    }

    @SuppressWarnings("unchecked")
    private Response toResponse(HttpRequest request,
                                RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response)
            throws IOException {
        int status = response.getStatusCode().value();
        // Some answers (like a plain 401) have no body at all
        if (response.getHeaders().getContentLength() == 0) {
            return new Response(status, Map.of());
        }
        // Read as a general Object: an answer can be a JSON object { } or a JSON list [ ]
        Object body = response.bodyTo(Object.class);
        if (body instanceof Map<?, ?> map) {
            return new Response(status, (Map<String, Object>) map);
        }
        if (body instanceof List<?> list) {
            return new Response(status, Map.of("items", list));
        }
        return new Response(status, Map.of());
    }
}