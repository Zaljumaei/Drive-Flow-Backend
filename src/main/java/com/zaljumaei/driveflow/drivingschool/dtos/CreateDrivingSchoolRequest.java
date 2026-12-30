package com.zaljumaei.driveflow.drivingschool.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.zaljumaei.driveflow.common.Address;

/**
 * This dto can be used by creating a drivingschool in the system by the system admin.
 *
 * @param name The name of drivingSchool.
 * @param email The email of drivingSchool.
 * @param phoneNumber The phone number of drivingSchool
 * @param address The address of drivingSchool.
 *
 */
public record CreateDrivingSchoolRequest (
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotBlank String phoneNumber,
        @NotNull Address address
) { }
