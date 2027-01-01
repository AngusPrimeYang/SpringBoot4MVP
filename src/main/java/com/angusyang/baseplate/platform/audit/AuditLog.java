package com.angusyang.baseplate.platform.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Instant occurredAt = Instant.now();
    private String actor;
    private String action;
    private String resource;
    private String result;
    private long durationMs;
    private String source;
    private String traceId;

    @Column(length = 1000)
    private String detail;

    protected AuditLog() {}

    public AuditLog(String actor, String action, String resource, String result,
                    long durationMs, String source, String traceId, String detail) {
        this.actor = actor;
        this.action = action;
        this.resource = resource;
        this.result = result;
        this.durationMs = durationMs;
        this.source = source;
        this.traceId = traceId;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public String getActor() { return actor; }
    public String getAction() { return action; }
    public String getResult() { return result; }
    public String getSource() { return source; }
}
