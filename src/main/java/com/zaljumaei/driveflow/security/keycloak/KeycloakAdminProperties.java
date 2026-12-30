package com.zaljumaei.driveflow.security.keycloak;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Holds the validated realm, client credentials, and HTTP timeouts for Keycloak administration. */
@Validated
@ConfigurationProperties(prefix = "driveflow.keycloak.admin")
public record KeycloakAdminProperties(

        @NotBlank String baseUrl,

        @NotBlank String realm,

        @NotBlank String clientId,

        @NotBlank String clientSecret,

        @NotNull Duration connectTimeout,

        @NotNull Duration readTimeout
) {}
