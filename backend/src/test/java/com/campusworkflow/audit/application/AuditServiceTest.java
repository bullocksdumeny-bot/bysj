package com.campusworkflow.audit.application;

import com.campusworkflow.audit.domain.AuditAction;
import com.campusworkflow.audit.domain.AuditRecord;
import com.campusworkflow.audit.domain.AuditResult;
import com.campusworkflow.audit.infrastructure.AuditRecordMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditServiceTest {
    @Test
    void createsAuditRecordWithActorObjectAndResult() {
        AuditRecordMapper mapper = mock(AuditRecordMapper.class);
        AuditService service = new AuditService(mapper);

        service.record(7L, "admin", AuditAction.UPDATE, "USER", "12",
                AuditResult.SUCCESS, "updated", "127.0.0.1");

        ArgumentCaptor<AuditRecord> captor = ArgumentCaptor.forClass(AuditRecord.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getActorUserId()).isEqualTo(7L);
        assertThat(captor.getValue().getObjectType()).isEqualTo("USER");
        assertThat(captor.getValue().getResult()).isEqualTo("SUCCESS");
        assertThat(captor.getValue().getOccurredAt()).isNotNull();
    }
}
