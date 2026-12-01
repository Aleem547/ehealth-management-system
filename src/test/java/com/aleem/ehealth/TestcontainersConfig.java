package com.aleem.ehealth;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

// Starts a fresh PostgreSQL in Docker for the tests.
// @ServiceConnection points the app at this container automatically,
// so tests never touch your real ehealth database.
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        // Same image as compose.yaml, so tests run on exactly what production uses
        DockerImageName image = DockerImageName.parse("pgvector/pgvector:pg17")
                .asCompatibleSubstituteFor("postgres");
        return new PostgreSQLContainer(image);
    }
}