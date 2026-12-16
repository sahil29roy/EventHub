package com.eventhub.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized properties used for one-time initial administrator provisioning.
 */
@ConfigurationProperties(prefix = "app.admin.init")
public record AdminInitProperties(
    String email,
    String password,
    String firstName,
    String lastName
) {
}
