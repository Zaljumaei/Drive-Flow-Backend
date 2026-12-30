package com.zaljumaei.driveflow.security.user;

import com.zaljumaei.driveflow.drivingschool.domain.DrivingSchool;
import com.zaljumaei.driveflow.drivingschool.repository.DrivingSchoolRepository;
import com.zaljumaei.driveflow.drivingschool.service.DrivingSchoolService;
import com.zaljumaei.driveflow.instructor.service.InstructorService;
import com.zaljumaei.driveflow.security.keycloak.KeycloakAccounts;
import com.zaljumaei.driveflow.student.service.StudentService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import com.zaljumaei.driveflow.common.PersonDetails;
import com.zaljumaei.driveflow.instructor.domain.Instructor;
import com.zaljumaei.driveflow.student.domain.Student;

/** Links existing driving schools, students, and instructors to Keycloak identities and local accounts. */
@Service
public class AccountProvisioningService {

    private final CurrentUserService currentUser;
    private final UserAccountRepository accountRepository;
    private final StudentService students;
    private final InstructorService instructors;
    private final KeycloakAccounts keycloak;
    private final DrivingSchoolRepository drivingSchoolRepository;

    /** Connects profile and account lookups with the current user and Keycloak administration services. */
    public AccountProvisioningService(CurrentUserService currentUser, UserAccountRepository accounts,
                                      StudentService students, InstructorService instructors,
                                      KeycloakAccounts keycloak, DrivingSchoolRepository drivingSchoolRepository) {
        this.currentUser = currentUser;
        this.accountRepository = accounts;
        this.students = students;
        this.instructors = instructors;
        this.keycloak = keycloak;
        this.drivingSchoolRepository = drivingSchoolRepository;
    }

    /**
     * Allow another service to create account for the drivingSchool.
     * This methode assume that the driving school entity is existed.
     *
     * @param drivingSchoolId The id of new driving school.
     * @return account of created driving school.
     */
    @Transactional
    public UserAccount provisionDrivingSchool(String drivingSchoolId) {
        DrivingSchool drivingSchool = this.drivingSchoolRepository.findById(drivingSchoolId)
                .orElseThrow(() -> new EntityNotFoundException("DrivingSchool is not found."));
        
        Optional<UserAccount> userAccount = accountRepository.findByDrivingSchool_IdAndRole(drivingSchoolId, Role.SCHOOL_ADMIN);
        if(userAccount.isPresent()){
            return userAccount.get();
        }
        //create account.
        UserAccount schoolAdminAccount = createAccount(
                Role.SCHOOL_ADMIN,
                drivingSchoolId,
                drivingSchoolId,
                PersonDetails.builder().email(drivingSchool.getEmail()).firstName(drivingSchool.getName()).build());


        boolean isAdminProvisied = keycloak.sendInvitationIfPending(schoolAdminAccount.getKeycloakUserId());

        accountRepository.save(schoolAdminAccount);
        return schoolAdminAccount;
    }

    /** Reuses the student’s account in the administrator’s school or creates and links one. */
    @Transactional
    public UserAccount provisionStudent(String studentId) {
        String tenantId = adminTenant();
        Student student = students.findEntityById(studentId);

        return accountRepository.findByStudent_IdAndTenantId(studentId, tenantId).orElseGet(() -> {
            UserAccount account = createAccount(Role.STUDENT, tenantId, studentId, student.getPersonDetails());
            account.setStudent(student);
            return accountRepository.save(account);
        });
    }

    /** Reuses the instructor’s account in the administrator’s school or creates and links one. */
    @Transactional
    public UserAccount provisionInstructor(String instructorId) {
        String tenantId = adminTenant();
        Instructor instructor = instructors.findEntityById(instructorId);

        return accountRepository.findByInstructor_IdAndTenantId(instructorId, tenantId).orElseGet(() -> {
            UserAccount account = createAccount(Role.INSTRUCTOR, tenantId, instructorId,
                    instructor.getPersonDetails());
            account.setInstructor(instructor);
            return accountRepository.save(account);
        });
    }

    /** Returns the current school ID or rejects callers without the school administrator role. */
    private String adminTenant() {
        UserAccount admin = currentUser.getCurrentUser();
        if (admin.getRole() != Role.SCHOOL_ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A driving school admin is required");
        }
        return admin.getTenantId();
    }

    /**
     * Create account with the provided data for existed student/instructor.
     * This methode assume that the entity is already existed in the database.
     *
     * @param role The role of user.
     * @param tenantId The id of the driving school (tenant).
     * @param profileId The id of subject.
     * @param person The information of the person.
     * @return {@link UserAccount} object included all the needed data.
     */
    private UserAccount createAccount(Role role, String tenantId, String profileId, PersonDetails person) {
        if (person == null || !StringUtils.hasText(person.getEmail())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The profile needs an email address");
        }

        String email = person.getEmail().strip();
        String accountKey = role.name() + "\0" + tenantId + "\0" + profileId;
        String username = "driveflow-" + UUID.nameUUIDFromBytes(accountKey.getBytes(StandardCharsets.UTF_8));
        String keycloakUserId = keycloak.createUser(username, tenantId, person, email);

        keycloak.assignRealmRole(keycloakUserId, role);
        UserAccount account = new UserAccount();
        account.setKeycloakUserId(keycloakUserId);
        //account.setTenantId(tenantId);
        account.setEmail(email);
        account.setRole(role);
        return account;
    }
}
