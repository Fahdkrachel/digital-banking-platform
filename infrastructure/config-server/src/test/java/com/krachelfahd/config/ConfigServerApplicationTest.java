package com.krachelfahd.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.config.server.environment.EnvironmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Test
    void contextLoads_andEnvironmentRepositoryIsAvailable() {
        assertThat(environmentRepository).isNotNull();
    }

    @Test
    void actuatorHealth_returnsUp() {
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("UP");
    }

    @Test
    void applicationDefaultConfig_exposesSharedEurekaProperties() {
        ResponseEntity<String> response = restTemplate.getForEntity("/application/default", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("eureka.client.register-with-eureka");
        assertThat(response.getBody()).contains("eureka.client.fetch-registry");
    }
}
