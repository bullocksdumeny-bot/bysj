package com.campusworkflow.identity.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {
    private static final String SECRET = "test-only-jwt-secret-with-at-least-32-bytes";

    @Test
    void createsAndParsesAccessToken() {
        JwtService service = new JwtService(
                new JwtProperties("test", Duration.ofMinutes(15), Duration.ofDays(7), SECRET),
                new MockEnvironment().withProperty("spring.profiles.active", "test"));
        AuthenticatedUser user = new AuthenticatedUser(
                42L, "tester", "hash", "Tester", true, List.of("STUDENT"), List.of());

        assertThat(service.parseUserId(service.createAccessToken(user))).isEqualTo(42L);
    }

    @Test
    void rejectsExpiredAccessToken() throws InterruptedException {
        JwtService service = new JwtService(
                new JwtProperties("test", Duration.ofMillis(1), Duration.ofDays(7), SECRET),
                new MockEnvironment().withProperty("spring.profiles.active", "test"));
        AuthenticatedUser user = new AuthenticatedUser(
                42L, "tester", "hash", "Tester", true, List.of(), List.of());
        String token = service.createAccessToken(user);
        Thread.sleep(10);

        assertThat(service.isExpired(token)).isTrue();
        assertThatThrownBy(() -> service.parseUserId(token)).isInstanceOf(RuntimeException.class);
    }
}

