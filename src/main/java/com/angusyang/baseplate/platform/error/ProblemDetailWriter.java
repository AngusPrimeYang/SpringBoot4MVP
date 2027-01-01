package com.angusyang.baseplate.platform.error;

import com.angusyang.baseplate.platform.web.TraceIdFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;

/**
 * Writes the unified ProblemDetail body from filter-level code that runs
 * before the DispatcherServlet (and therefore before the
 * {@code @RestControllerAdvice}) exists. Same shape as the advice output:
 * type/title/status/detail/errorCode/traceId.
 */
public final class ProblemDetailWriter {
    private ProblemDetailWriter() {}

    public static void write(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType("application/problem+json");
        Map<String, Object> body = Map.of(
                "type", "https://baseplate.example/problems/" + code.name().toLowerCase(),
                "title", code.title(),
                "status", code.status().value(),
                "detail", code.title(),
                "errorCode", code.name(),
                "traceId", String.valueOf(MDC.get(TraceIdFilter.MDC_KEY)));
        response.getWriter().write(JsonMapper.builder().build().writeValueAsString(body));
    }
}
