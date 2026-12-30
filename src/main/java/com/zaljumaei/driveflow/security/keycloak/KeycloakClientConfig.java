package com.zaljumaei.driveflow.security.keycloak;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

/** Configures the HTTP client used by the Keycloak Admin API integration. */
@Configuration
public class KeycloakClientConfig {

    private final KeycloakAdminProperties keycloakAdminProperties;

    /** Uses the configured connection and read timeouts for administrative requests. */
    public KeycloakClientConfig(KeycloakAdminProperties keycloakAdminProperties){
        this.keycloakAdminProperties = keycloakAdminProperties;
    }

    /**
     * Creates a {@link RestClient} configured with connection and read timeouts
     * from the Keycloak admin properties so calls to Keycloak fail fast if the
     * identity provider is slow or not reachable.
     *
     * @return configured {@link RestClient} instance for Keycloak communication
     */
    @Bean("keycloakAdminRestClient")
    public RestClient keycloakRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(keycloakAdminProperties.connectTimeout())
                .build();

        JdkClientHttpRequestFactory jdkClientHttpRequestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        jdkClientHttpRequestFactory.setReadTimeout(keycloakAdminProperties.readTimeout());

        return RestClient.builder()
                .requestFactory(jdkClientHttpRequestFactory)
                .build();
    }
}
