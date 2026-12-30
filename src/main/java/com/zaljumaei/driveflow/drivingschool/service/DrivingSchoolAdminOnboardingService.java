package com.zaljumaei.driveflow.drivingschool.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.zaljumaei.driveflow.security.user.UserAccount;
import com.zaljumaei.driveflow.tenantmanagement.TenantContext;
import com.zaljumaei.driveflow.security.user.AccountProvisioningService;

/**
 * Handles the provisioning of the initial administrator account
 * for a newly created driving school.
 *
 * <p>Since user accounts are tenant-scoped, the driving school's ID
 * must be set as the current tenant before starting the database
 * transaction. This allows Hibernate to associate the new account
 * with the correct tenant.</p>
 *
 * <p>The tenant context is always cleared after provisioning to
 * prevent tenant information from leaking into subsequent requests
 * handled by the same thread.</p>
 *
 * <p>This service should be invoked without an existing transaction
 * so that the transaction starts after the tenant context is set.</p>
 */
@Service
@Slf4j
public class DrivingSchoolAdminOnboardingService {

    private final AccountProvisioningService accountProvisioning;
    private final TransactionTemplate transactionTemplate;
    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Creates the onboarding service and configures programmatic
     * transaction management for tenant-aware account provisioning.
     *
     * @param accountProvisioning service responsible for creating
     *                            the administrator account
     * @param transactionManager transaction manager used to execute
     *                           provisioning within a transaction
     */
    public DrivingSchoolAdminOnboardingService(
            AccountProvisioningService accountProvisioning,
            PlatformTransactionManager transactionManager
    ) {
        this.accountProvisioning = accountProvisioning;
        this.transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

    /**
     * Provisions the initial administrator account for a driving school.
     *
     * <p>Sets the current tenant before executing the provisioning
     * operation in a database transaction. The tenant context is
     * cleared regardless of whether provisioning succeeds or fails.</p>
     *
     * Since the SYSTEM_ADMIN is not associated with a specific tenant, no tenant ID
     * is available in the current TenantContext.
     *
     * When the SYSTEM_ADMIN create a new Driving-School, and then want to activate
     * its account, Hibernate need a tenant ID for persist this entity (account)into DB,
     * which is not found in the context, so we set it here manually to avoid errors.
     *
     * @param drivingSchoolId ID of the driving school that owns
     *                        the administrator account
     * @return the provisioned administrator's user account
     */
    public UserAccount provisionAdmin(String drivingSchoolId) {

        TenantContext.setCurrentTenant(drivingSchoolId);

        try {
            String sessionTenant = entityManager
                    .unwrap(Session.class)
                    .getTenantIdentifier();

            log.info("Context tenant: {}",
                    TenantContext.getCurrentTenant());

            log.info("Hibernate session tenant: {}",
                    sessionTenant);

            return transactionTemplate.execute(status ->
                    accountProvisioning.provisionDrivingSchool(
                            drivingSchoolId
                    )
            );
        } finally {
            TenantContext.removeCurrentTenant();
        }
    }
}