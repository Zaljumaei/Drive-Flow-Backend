package com.zaljumaei.driveflow.security.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Provides lookups for local accounts by profile, school, and Keycloak identity. */
public interface UserAccountRepository extends JpaRepository<UserAccount, String> {

    /** Finds the account linked to a student in the specified school. */
    Optional<UserAccount> findByStudent_IdAndTenantId(String studentId, String tenantId);

    /** Finds the account linked to an instructor in the specified school. */
    Optional<UserAccount> findByInstructor_IdAndTenantId(String instructorId, String tenantId);

    /** Finds the account matching both the JWT subject and the school ID. */
    Optional<UserAccount> findByKeycloakUserIdAndTenantId(
            String keycloakUserId, String tenantId
    );

    /** Looks up a local account by its Keycloak user ID. */
    Optional<UserAccount> findByKeycloakUserId(String keycloakUserId);

    /** Finds an account with the requested role in the specified driving school. */
    Optional<UserAccount> findByDrivingSchool_IdAndRole(String drivingSchoolId, Role role);
}
