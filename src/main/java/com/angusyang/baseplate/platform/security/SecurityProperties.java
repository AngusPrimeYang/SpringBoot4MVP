package com.angusyang.baseplate.platform.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "baseplate.security")
public record SecurityProperties(String jwtSecret, String jwtIssuer, long jwtTtlMinutes,
                                 List<String> corsAllowedOrigins) {
}
