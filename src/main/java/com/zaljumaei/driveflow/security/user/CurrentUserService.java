package com.zaljumaei.driveflow.security.user;

import com.zaljumaei.driveflow.tenantmanagement.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;


/** Resolves the authenticated Keycloak identity to an active account in the current school. */
@Service
public class CurrentUserService {

    private final UserAccountRepository userAccountRepository;

    /** Uses the repository to look up local accounts by Keycloak identity and tenant. */
    public CurrentUserService(
            UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    /** Returns the JWT subject or throws an authentication exception if no JWT is available. */
    public String getKeycloakUserId() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (!(authentication instanceof JwtAuthenticationToken jwtAuth)) {
            throw new AuthenticationCredentialsNotFoundException(
                    "No authenticated JWT found"
            );
        }

        return jwtAuth.getToken().getSubject(); // The instanceof check above binds jwtAuth.
    }

    /** Loads the account for the current subject and tenant, rejecting missing or disabled accounts. */
    @Transactional(readOnly = true)
    public UserAccount getCurrentUser() {

        String keycloakUserId = getKeycloakUserId();
        String tenantId = TenantContext.getCurrentTenant();

        Optional<UserAccount> userByKeyCloak = userAccountRepository.findByKeycloakUserId(keycloakUserId);

        UserAccount user = userAccountRepository
                .findByKeycloakUserIdAndTenantId(keycloakUserId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User account is not registered in Drive-Flow"
                ));

        if (!user.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is disabled"
            );
        }

        return user;
    }
}
