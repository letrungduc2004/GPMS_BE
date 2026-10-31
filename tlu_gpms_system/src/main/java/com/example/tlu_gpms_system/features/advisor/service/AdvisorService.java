package com.example.tlu_gpms_system.features.advisor.service;

import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AdvisorService {

    void assignAdvisors(String semesterId, AssignAdvisorsRequest request);

    default void assignAdvisors(Long semesterId, AssignAdvisorsRequest request) {
        assignAdvisors(String.valueOf(semesterId), request);
    }

    TeacherImportResponse importAdvisorsExcel(String semesterId, MultipartFile file);

    default TeacherImportResponse importAdvisorsExcel(Long semesterId, MultipartFile file) {
        return importAdvisorsExcel(String.valueOf(semesterId), file);
    }

    List<TeacherResponse> getAvailableTeachers(String semesterId);

    default List<TeacherResponse> getAvailableTeachers(Long semesterId) {
        return getAvailableTeachers(String.valueOf(semesterId));
    }

    List<TeacherResponse> getAvailableTeachers(String semesterId, String keyword);

    // Lấy danh sách GVHD đã phân công trong kỳ (từ bảng semester_advisor)
    List<SemesterAdvisorResponse> getAssignedAdvisors(String semesterId, String keyword);

    default List<SemesterAdvisorResponse> getAssignedAdvisors(String semesterId) {
        return getAssignedAdvisors(semesterId, null);
    }

    default List<SemesterAdvisorResponse> getAssignedAdvisors(Long semesterId) {
        return getAssignedAdvisors(semesterId != null ? String.valueOf(semesterId) : null, null);
    }

    List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId);

    default List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(Long semesterId) {
        return getAdvisorTitleQuotas(semesterId != null ? String.valueOf(semesterId) : null);
    }

    List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, List<AdvisorTitleQuotaDTO> quotas);

    default List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(Long semesterId, List<AdvisorTitleQuotaDTO> quotas) {
        return saveAdvisorTitleQuotas(semesterId != null ? String.valueOf(semesterId) : null, quotas);
    }

    // Cập nhật hạn mức hướng dẫn riêng cho từng giáo viên trong kỳ
    SemesterAdvisorResponse updateAdvisorQuota(String semesterId, String teacherOrAdvisorId, Integer maxStudents);
}
