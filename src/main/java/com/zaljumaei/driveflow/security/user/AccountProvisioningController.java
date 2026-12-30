package com.zaljumaei.driveflow.security.user;

import com.zaljumaei.driveflow.security.keycloak.KeycloakAccounts;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Handles school administrator requests to activate existing student and instructor profiles. */
@RestController
@RequestMapping("/api/admin")
public class AccountProvisioningController {

    private final AccountProvisioningService provisioning;
    private final KeycloakAccounts keycloak;

    /** Coordinates local account provisioning with Keycloak invitations. */
    public AccountProvisioningController(AccountProvisioningService provisioning, KeycloakAccounts keycloak) {
        this.provisioning = provisioning;
        this.keycloak = keycloak;
    }

    /** Provisions the student account and requests an invitation if password setup is pending. */
    @PostMapping("/students/{id}/account")
    public ProvisionedAccount provisionStudent(@PathVariable String id) {
        return invite(provisioning.provisionStudent(id));
    }

    /** Provisions the instructor account and requests an invitation if password setup is pending. */
    @PostMapping("/instructors/{id}/account")
    public ProvisionedAccount provisionInstructor(@PathVariable String id) {
        return invite(provisioning.provisionInstructor(id));
    }

    // TODO: Move invitation handling out of the controller.
    /** Rejects disabled accounts and requests any pending invitation after the account transaction commits. */
    private ProvisionedAccount invite(UserAccount account) {
        if (!account.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The account is disabled");
        }
        // Sending the mail after the database commit allows retry after a mail failure.
        boolean invitationSent = keycloak.sendInvitationIfPending(account.getKeycloakUserId());
        return new ProvisionedAccount(account.getId(), account.getEmail(), account.getRole(), invitationSent);
    }

    /** Reports the local account details and whether Keycloak accepted an invitation request. */
    public record ProvisionedAccount(String id, String email, Role role, boolean invitationSent) {}
}
