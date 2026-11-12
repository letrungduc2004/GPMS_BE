package com.example.tlu_gpms_system.features.registration.service;

import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import java.util.List;
import java.util.UUID;

public interface AdvisorRegistrationService {
    AdvisorRegistrationResponse getCurrentRegistration();
    List<AdvisorRegistrationResponse> getRegistrationHistory(UUID semesterPublicId);
    List<AvailableAdvisorResponse> getAvailableAdvisors(UUID semesterPublicId);
    AdvisorRegistrationResponse submit(SubmitAdvisorRegistrationRequest request);
    AdvisorRegistrationResponse update(UpdateAdvisorRegistrationRequest request);
    RegistrationOverviewResponse getRegistrationOverview(UUID semesterPublicId);
    long countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId);
    long countUsedQuotaByLecturer(Long semesterId, Long lecturerId);

    boolean hasRegistrationsWithLecturer(Long lecturerId);
}

