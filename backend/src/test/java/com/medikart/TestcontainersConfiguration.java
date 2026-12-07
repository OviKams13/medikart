package com.medikart;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

/** Real MongoDB for integration tests: same image and replica set mode as infra/docker-compose.yml. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    // 8.0.37+ is required on Linux kernels 6.19+ (GitHub runners, SERVER-121912). Same tag in
    // infra/docker-compose.yml and .github/workflows/ci.yml: checked by MongoImageVersionTests.
    static final DockerImageName MONGO_IMAGE = DockerImageName.parse("mongo:8.0.38");

    @Bean
    @ServiceConnection
    MongoDBContainer mongoDbContainer() {
        return new MongoDBContainer(MONGO_IMAGE).withReplicaSet();
    }
}
