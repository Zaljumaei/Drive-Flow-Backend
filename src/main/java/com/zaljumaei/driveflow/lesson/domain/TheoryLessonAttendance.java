package com.zaljumaei.driveflow.lesson.domain;

import com.zaljumaei.driveflow.student.enrollment.StudentLicenseEnrollment;
import com.zaljumaei.driveflow.common.TenantScopedEntity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Class to manage student and the status for TheoryLesson.
 * For TheoryLesson we need Information like who attend it, which Topic,
 * so the class {@link TheoryLesson} is not enough.
 */
@Entity
@Getter
@Setter
public class TheoryLessonAttendance extends TenantScopedEntity {

    @ManyToOne
    @JoinColumn(name = "student_license_enrollment_id")
    private StudentLicenseEnrollment studentLicenseEnrollment;

    @ManyToOne
    @JoinColumn(name = "theory_lesson_id")
    private TheoryLesson  theoryLesson;

    @Enumerated(EnumType.STRING)
    private TheoryLessonStatus status;

    private LocalDateTime confirmedAt;

    private String notes;

}
