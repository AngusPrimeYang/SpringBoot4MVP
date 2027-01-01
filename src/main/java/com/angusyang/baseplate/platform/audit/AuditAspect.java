package com.angusyang.baseplate.platform.audit;

import com.angusyang.baseplate.platform.web.TraceIdFilter;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.regex.Pattern;

@Aspect
@Component
public class AuditAspect {
    private static final Pattern SENSITIVE =
            Pattern.compile("(?i)(password|token|secret)(\\s*[=:]\\s*)[^,\\s)]+");

    private final AuditService auditService;

    public AuditAspect(AuditService auditService) {
        this.auditService = auditService;
    }

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        long start = System.nanoTime();
        String result = "SUCCESS";
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            result = "FAILURE:" + ex.getClass().getSimpleName();
            throw ex;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            auditService.record(new AuditLog(
                    currentActor(), auditable.action(), auditable.resource(), result, ms,
                    "REST", MDC.get(TraceIdFilter.MDC_KEY),
                    sanitize(Arrays.toString(joinPoint.getArgs()))));
        }
    }

    private String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || !auth.isAuthenticated() ? "anonymous" : auth.getName();
    }

    static String sanitize(String raw) {
        String masked = SENSITIVE.matcher(raw).replaceAll("$1$2***");
        return masked.length() > 1000 ? masked.substring(0, 1000) : masked;
    }
}
