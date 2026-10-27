package com.example.tlu_gpms_system.features.advisor.service;

import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import org.springframework.web.multipart.MultipartFile;

public interface AdvisorService {

    void assignAdvisors(String semesterId, AssignAdvisorsRequest request);

    default void assignAdvisors(Long semesterId, AssignAdvisorsRequest request) {
        assignAdvisors(String.valueOf(semesterId), request);
    }

    TeacherImportResponse importAdvisorsExcel(String semesterId, MultipartFile file);

    default TeacherImportResponse importAdvisorsExcel(Long semesterId, MultipartFile file) {
        return importAdvisorsExcel(String.valueOf(semesterId), file);
    }
}
