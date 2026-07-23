package com.campusworkflow.common.exception;

import com.campusworkflow.common.api.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {
    @Test
    void mapsMethodSecurityDenialToForbidden() {
        var response = new GlobalExceptionHandler()
                .handleAccessDeniedException(new AccessDeniedException("denied"));

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.FORBIDDEN.code());
    }
}
