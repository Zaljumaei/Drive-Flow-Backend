package com.zaljumaei.driveflow.drivingschool.service;

import com.zaljumaei.driveflow.common.BaseService;
import com.zaljumaei.driveflow.drivingschool.domain.DrivingSchool;
import com.zaljumaei.driveflow.drivingschool.dtos.CreateDrivingSchoolRequest;
import com.zaljumaei.driveflow.drivingschool.dtos.DrivingSchoolRequest;
import com.zaljumaei.driveflow.drivingschool.dtos.DrivingSchoolResponse;

import java.util.List;

public interface DrivingSchoolService {

    DrivingSchoolResponse create(CreateDrivingSchoolRequest request);

    DrivingSchoolResponse update(String id, DrivingSchoolRequest request);

    DrivingSchoolResponse findById(String id);

    DrivingSchool findEntityById(String drivingSchoolId);

    DrivingSchoolResponse findByName(String drivingSchoolName);

    List<DrivingSchoolResponse> findAllDrivingSchools();

    void delete(String id);
}
