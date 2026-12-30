package com.zaljumaei.driveflow.security.keycloak;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.zaljumaei.driveflow.security.user.Role;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.zaljumaei.driveflow.common.PersonDetails;

/** Manages Keycloak identities, realm roles, and account activation emails for DriveFlow. */
@Component
public class KeycloakAccounts {

    /**
     * Actions that users must complete when activating their account.
     *
     * VERIFY_EMAIL: Confirm the email address.
     * UPDATE_PASSWORD: Set a personal password.
     */
    private static final List<String> INVITATION_ACTIONS = List.of("VERIFY_EMAIL", "UPDATE_PASSWORD");

    private final RestClient client;
    private final String issuer;

    // Keycloak Admin API endpoint for managing users.
    private final String usersUrl;
    private final String clientId;
    private final String clientSecret;

    /** Derives the user administration endpoint from the realm issuer and configures service account access. */
    public KeycloakAccounts(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
            String issuer,

            @Value("${driveflow.keycloak.admin.client-id:}")
            String clientId,

            @Value("${driveflow.keycloak.admin.client-secret:}")
            String clientSecret,

            @Qualifier("keycloakAdminRestClient")
            RestClient restClient
    ) {

        this.issuer = issuer.replaceFirst("/$", "");
        this.usersUrl = this.issuer.replaceFirst("/realms/([^/]+)$", "/admin/realms/$1") + "/users";// Convert the realm issuer path to the Admin API users path.
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.client = restClient;

    }

    /**
     * Create a new user in Keycloak.
     *
     * If the username already exists, attempt to recover the
     * existing identity instead of creating another user.
     *
     * @param username Unique Keycloak username.
     * @param tenantId Driving school ID.
     * @param person Personal information of the user.
     * @param email User's email address.
     * @return Keycloak user ID.
     */
    public String createUser(String username, String tenantId, PersonDetails person, String email) {
        String token = serviceToken();
        var attributes = Map.of("tenant_id", List.of(tenantId),
                                "driveflow_profile", List.of(username));
        var body = Map.of(
                "username", username,
                "email", email,
                "firstName", person.getFirstName() == null ? "" : person.getFirstName(),
                "lastName", person.getLastName() == null ? "" : person.getLastName(),
                "enabled", true,
                "requiredActions", INVITATION_ACTIONS,
                "attributes", attributes
        );

        try {
            //HTTP-Post
            URI location = client.post().uri(usersUrl)
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().toBodilessEntity().getHeaders().getLocation();
            if (location != null && location.getPath() != null) {
                String id = location.getPath().substring(location.getPath().lastIndexOf('/') + 1);
                if (StringUtils.hasText(id)) {
                    return id;
                }
            }
            return recoverUser(token, username, tenantId, email);
        } catch (RestClientResponseException ex) {
            // HTTP 409 Conflict: The username may already exist.
            // Check whether it is the expected DriveFlow identity.
            String responseBodyAsString = ex.getResponseBodyAsString();
            String test = ex.getResponseHeaders().getFirst("WWW-Authenticate");
            if (ex.getStatusCode().value() == 409) {
                return recoverUser(token, username, tenantId, email);
            }
            throw keycloakUnavailable("Keycloak could not create the account", ex);
        } catch (RestClientException ex) {
            throw keycloakUnavailable("Keycloak could not create the account", ex);
        }
    }

    /**
     * Recover an existing Keycloak user by exact username.
     *
     * Verify email and custom attributes before returning the ID.
     * This helps handle retries after an earlier partial failure.
     *
     * @return Existing Keycloak user ID.
     * @throws ResponseStatusException If no matching identity exists.
     */
    private String recoverUser(String token, String username, String tenantId, String email) {
        try {
            var matches = client.get().uri(usersUrl + "?username={username}&exact=true", username)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().body(new ParameterizedTypeReference<List<KeycloakUser>>() {});
            if (matches != null && matches.size() == 1) {
                var user = matches.getFirst();
                if (StringUtils.hasText(user.id()) && username.equals(user.username())
                        && email.equalsIgnoreCase(user.email()) && user.attributes() != null
                        && List.of(tenantId).equals(user.attributes().get("tenant_id"))
                        && List.of(username).equals(user.attributes().get("driveflow_profile"))) {
                    return user.id();
                }
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The username or email is already in use in Keycloak");
        } catch (RestClientException ex) {
            throw keycloakUnavailable("Keycloak could not look up the account", ex);
        }
    }

    /**
     * Send an activation email if password setup is still pending.
     *
     * @param keycloakUserId Existing Keycloak user ID.
     * @return true if an invitation request was submitted,
     *         false if UPDATE_PASSWORD is no longer required.
     */
    public boolean sendInvitationIfPending(String keycloakUserId) {
        String token = serviceToken();
        try {
            var user = client.get().uri(usersUrl + "/{id}", keycloakUserId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().body(KeycloakUser.class);
            if (user == null) {
                throw keycloakUnavailable("Keycloak returned an empty user response", null);
            }
            if (user.requiredActions() == null || !user.requiredActions().contains("UPDATE_PASSWORD")) {
                return false;
            }
            client.put().uri(usersUrl + "/{id}/execute-actions-email", keycloakUserId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(INVITATION_ACTIONS)
                    .retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException ex) {
            throw keycloakUnavailable("The account was saved, but Keycloak could not send the invitation", ex);
        }
    }


    /** Looks up the realm role by name and assigns it to the specified Keycloak user. */
    public void assignRealmRole(String keycloakUserId, Role role) {

        String token = serviceToken();

        String realmAdminUrl =
                usersUrl.substring(0, usersUrl.length() - "/users".length());

        // Load the realm role from Keycloak.
        KeycloakRole keycloakRole = client.get()
                .uri(realmAdminUrl + "/roles/{name}", role.name())
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(KeycloakRole.class);

        if (keycloakRole == null || keycloakRole.id() == null) {
            throw new IllegalStateException(
                    "Keycloak role not found: " + role.name());
        }

        // Assign the realm role to the user.
        client.post()
                .uri(usersUrl + "/{id}/role-mappings/realm", keycloakUserId)
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(keycloakRole))
                .retrieve()
                .toBodilessEntity();
    }


    /**
     * Obtain an admin access token from Keycloak.
     *
     * Uses the OAuth2 Client Credentials grant.
     * No end-user username or password is required.
     *
     * @return Access token of the administrative service account.
     */
    private String serviceToken() {
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(clientSecret)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The Keycloak account provisioning client is not configured");
        }

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        try {
            var token = client.post().uri(issuer + "/protocol/openid-connect/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve().body(ServiceToken.class);
            if (token == null || !StringUtils.hasText(token.accessToken())) {
                throw keycloakUnavailable("Keycloak returned no service token", null);
            }
            return token.accessToken();
        } catch (RestClientException ex) {
            throw keycloakUnavailable("Keycloak could not authenticate the provisioning client", ex);
        }
    }

    /** Maps a Keycloak failure to HTTP 502 and preserves its cause. */
    private ResponseStatusException keycloakUnavailable(String message, Throwable cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    /** Maps the access token returned by the client credentials grant. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ServiceToken(@JsonProperty("access_token") String accessToken) {}

    /**
     * Represents the Keycloak user fields needed by DriveFlow.
     *
     * Other JSON properties are ignored.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record KeycloakUser(String id,
                                String username,
                                String email,
                                Map<String, List<String>> attributes,
                                List<String> requiredActions)
    {}

    /** Carries the role ID and name required for a Keycloak realm role mapping. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record KeycloakRole(String id, String name)
    { }
}
