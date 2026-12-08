package com.aleem.ehealth;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

// Every integration test extends this, so they all share one app and one database.
// Spring caches the started app between test classes, so the container starts only once.
// RANDOM_PORT starts the real web server on a free port, so tests can send real HTTP requests.
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.admin.email=admin@test.local",
                "app.admin.password=Admin@12345",
                // Base64 of the text "test-only-secret-key-32-bytes!!!" (exactly 32 bytes).
                // Obviously fake and only ever used in tests, so it's safe to commit.
                "app.jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMhISE=",
                "app.jwt.expiry=1h",
                // Tests have no Ollama, so don't embed documents on startup
                "app.knowledge.ingest-on-startup=false",
                // Tests create exactly the doctors they need
                "app.demo.seed-doctors=false",
                // Tests run the reminder check themselves, at the moment they choose
                "app.reminders.enabled=false"
        })
@Import(TestcontainersConfig.class)
public abstract class IntegrationTestBase {
}