package com.angusyang.baseplate.platform.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /** REQUIRES_NEW so the audit row survives a business-transaction rollback. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditLog log) {
        repository.save(log);
    }
}
