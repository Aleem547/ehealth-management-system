package com.aleem.ehealth;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

// Every integration test extends this, so they all share one app and one database.
// Spring caches the started app between test classes, so the container starts only once.
@SpringBootTest(properties = {
        "app.admin.email=admin@test.local",
        "app.admin.password=Admin@12345",
        // Base64 of the text "test-only-secret-key-32-bytes!!!" (exactly 32 bytes).
        // Obviously fake and only ever used in tests, so it's safe to commit.
        "app.jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMhISE=",
        "app.jwt.expiry=1h"
})
@Import(TestcontainersConfig.class)
public abstract class IntegrationTestBase {
}