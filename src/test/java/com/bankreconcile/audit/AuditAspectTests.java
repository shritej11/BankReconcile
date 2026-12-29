package com.bankreconcile.audit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.bankreconcile.enums.AuditAction;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.service.AuditLogService;

class AuditAspectTests {
    private final AuditLogService logs = mock(AuditLogService.class);
    private final AuditAspect aspect = new AuditAspect(logs);
    private final ProceedingJoinPoint call = mock(ProceedingJoinPoint.class);
    private final Auditable annotation = mock(Auditable.class);

    @Test
    void outerRollbackNeverProducesSuccess() throws Throwable {
        when(annotation.value()).thenReturn(AuditAction.BATCH_EXECUTION);
        when(call.getArgs()).thenReturn(new Object[]{42L});
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            aspect.audit(call, annotation);
            verifyNoInteractions(logs);
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    listener -> listener.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            var captured = ArgumentCaptor.forClass(AuditLog.class);
            verify(logs).record(captured.capture());
            var entry = captured.getValue();
            assertEquals(AuditLog.Status.FAILED, entry.getStatus());
            assertEquals(AuditLog.Actor.SYSTEM, entry.getActor());
            assertEquals(42L, entry.getResourceId());
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @Test
    void loginFailureDoesNotCopyCredentialsOrExceptionMessage() throws Throwable {
        when(annotation.value()).thenReturn(AuditAction.LOGIN);
        when(call.getArgs()).thenReturn(new Object[]{"private input"});
        var failure = new IllegalArgumentException("sensitive detail");
        when(call.proceed()).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> aspect.audit(call, annotation)));
        var captured = ArgumentCaptor.forClass(AuditLog.class);
        verify(logs).record(captured.capture());
        assertEquals("IllegalArgumentException", captured.getValue().getFailureType());
        assertEquals(AuditLog.Actor.ANONYMOUS, captured.getValue().getActor());
        assertNull(captured.getValue().getResourceId());
    }

    @Test
    void auditOutageDoesNotMaskBusinessException() throws Throwable {
        when(annotation.value()).thenReturn(AuditAction.DELETE_TRANSACTION);
        when(call.getArgs()).thenReturn(new Object[]{12L});
        var failure = new IllegalArgumentException();
        when(call.proceed()).thenThrow(failure);
        doThrow(new IllegalStateException()).when(logs).record(any());
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> aspect.audit(call, annotation)));
        verify(logs).record(any());
    }
}
