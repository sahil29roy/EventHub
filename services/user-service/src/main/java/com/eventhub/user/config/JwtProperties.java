package com.eventhub.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized JWT signing and token expiration properties.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
    String secret,
    long accessExpirationMs,
    long refreshExpirationMs
) {
}
