package com.zaljumaei.driveflow.security;

import com.zaljumaei.driveflow.security.user.CurrentUserService;
import com.zaljumaei.driveflow.security.user.Role;
import com.zaljumaei.driveflow.security.user.UserAccount;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Exposes the signed-in user’s Keycloak identity and local DriveFlow account. */
@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final CurrentUserService currentUserService;

    /** Uses the current user service to resolve the local account. */
    public AuthenticationController(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    /** Returns the subject and preferred username from the access token. */
    @GetMapping("/me")
    public Map<String, String> getCurrentUser(@AuthenticationPrincipal Jwt jwt)
    {

        return Map.of(
                "userId", jwt.getSubject(),
                "username", jwt.getClaimAsString("preferred_username")
        );
    }

    /** Returns the active account and its linked profile IDs within a read-only transaction. */
    @GetMapping("/me/account")
    @Transactional(readOnly = true)
    public ResponseEntity<AccountDetails> getCurrentAccount() {

        UserAccount user = currentUserService.getCurrentUser();

        return ResponseEntity.ok(new AccountDetails(
                user.getId(), user.getEmail(), user.isActive(), user.getTenantId(), user.getRole(),
                user.getStudent() == null ? null : user.getStudent().getId(),
                user.getInstructor() == null ? null : user.getInstructor().getId()
        ));
    }

    /** Describes the local account, including its school, role, and optional profile links. */
    public record AccountDetails(String id,
                                 String email,
                                 boolean active,
                                 String tenantId,
                                 Role role,
                                 String studentId,
                                 String instructorId)
    {}
}
