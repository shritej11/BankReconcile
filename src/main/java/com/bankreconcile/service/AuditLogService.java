package com.bankreconcile.service;

import java.time.Instant;
import java.util.ArrayList;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import com.bankreconcile.enums.AuditAction;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.repository.AuditLogRepository;

@Service
public class AuditLogService {
    private final AuditLogRepository logs;

    public AuditLogService(AuditLogRepository logs) {
        this.logs = logs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditLog entry) {
        logs.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> search(String username, AuditAction action, AuditLog.Status status,
            Instant from, Instant to, int page, int size) {
        Specification<AuditLog> filter = (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();
            if (username != null) predicates.add(cb.equal(root.get("username"), username));
            if (action != null) predicates.add(cb.equal(root.get("action"), action));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), to));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return logs.findAll(filter, PageRequest.of(page, size, Sort.Direction.DESC, "occurredAt", "id"));
    }
}
