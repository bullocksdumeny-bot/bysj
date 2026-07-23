package com.campusworkflow.platform.health;

import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthEndpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthControllerTest {

    @Test
    void returnsHealthUsingUnifiedEnvelope() {
        HealthEndpoint endpoint = mock(HealthEndpoint.class);
        when(endpoint.health()).thenReturn(Health.up().build());
        HealthController controller = new HealthController(endpoint);

        var response = controller.health();

        assertThat(response.code()).isEqualTo("COMMON-0000");
        assertThat(response.data()).containsEntry("status", "UP");
    }
}

