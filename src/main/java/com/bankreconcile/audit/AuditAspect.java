package com.bankreconcile.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.slf4j.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.bankreconcile.dto.*;
import com.bankreconcile.enums.AuditAction;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.model.AuditLog.Actor;
import com.bankreconcile.model.ReconciliationBatch;
import com.bankreconcile.service.AuditLogService;

@Aspect
@Component
@Order(0) // Surround the service transaction so commit failures are visible.
public class AuditAspect {
    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);
    private final AuditLogService logs;

    public AuditAspect(AuditLogService logs) {
        this.logs = logs;
    }

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint call, Auditable auditable) throws Throwable {
        var action = auditable.value();
        Object[] args = call.getArgs();
        Long target = args.length > 0 && args[0] instanceof Long id ? id : null;
        Object result;
        try {
            result = call.proceed();
        } catch (Throwable failure) {
            write(actor(action, null), action, target, failure.getClass().getSimpleName());
            throw failure;
        }

        var who = actor(action, result);
        Long id = switch (result) {
            case UserResponseDTO user -> user.id();
            case TransactionResponseDTO transaction -> transaction.getId();
            case FileUploadResponseDTO upload -> upload.getImportId();
            case DisputeResponseDTO dispute -> dispute.id();
            case ReconciliationResponseDTO run -> run.runId();
            case ReconciliationBatch batch -> batch.getId();
            case null, default -> target;
        };

        // A batch tasklet owns an outer transaction. Wait for its actual outcome.
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    write(who, action, id, switch (status) {
                        case STATUS_COMMITTED -> null;
                        case STATUS_ROLLED_BACK -> "TransactionRolledBack";
                        default -> "TransactionOutcomeUnknown";
                    });
                }
            });
        } else {
            write(who, action, id, null);
        }
        return result;
    }

    private record Identity(String name, Actor type) {}

    private Identity actor(AuditAction action, Object result) {
        if (result instanceof AuthResponseDTO login) {
            return new Identity(login.username(), Actor.USER);
        }
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (action == AuditAction.LOGIN || auth instanceof AnonymousAuthenticationToken) {
            return new Identity("ANONYMOUS", Actor.ANONYMOUS);
        }
        if (auth == null) {
            return new Identity("SYSTEM", Actor.SYSTEM);
        }
        return new Identity(auth.getName(), Actor.USER);
    }

    private void write(Identity who, AuditAction action, Long id, String failure) {
        try {
            logs.record(new AuditLog(who.name(), who.type(), action, id, failure));
        } catch (RuntimeException ex) {
            // A logging outage must not change a committed result or hide the original exception.
            log.error("Audit persistence failed for {} ({})", action, ex.getClass().getSimpleName());
        }
    }
}
