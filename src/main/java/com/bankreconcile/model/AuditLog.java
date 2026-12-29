package com.bankreconcile.model;

import java.time.Instant;
import com.bankreconcile.enums.AuditAction;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "audit_logs", indexes = {
    @Index(columnList = "occurred_at,id"),
    @Index(columnList = "username,occurred_at"),
    @Index(columnList = "action,occurred_at")
})
public class AuditLog {
    public enum Status { SUCCESS, FAILED }
    public enum Actor { USER, SYSTEM, ANONYMOUS }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(nullable = false)
    private String username;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Actor actor;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditAction action;
    private Long resourceId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;
    private String failureType;

    protected AuditLog() {}

    public AuditLog(String username, Actor actor, AuditAction action, Long resourceId, String failureType) {
        this.occurredAt = Instant.now();
        this.username = username;
        this.actor = actor;
        this.action = action;
        this.resourceId = resourceId;
        this.failureType = failureType;
        this.status = failureType == null ? Status.SUCCESS : Status.FAILED;
    }

    public Long getId() { return id; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getUsername() { return username; }
    public Actor getActor() { return actor; }
    public AuditAction getAction() { return action; }
    public Long getResourceId() { return resourceId; }
    public Status getStatus() { return status; }
    public String getFailureType() { return failureType; }
}
