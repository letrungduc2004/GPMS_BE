package com.example.tlu_gpms_system.features.semester.service;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface SemesterService {

    PageResponse<SemesterResponse> getAll(String keyword, String status, Pageable pageable);

    SemesterResponse getByPublicId(UUID publicId);

    SemesterResponse getCurrentSemester();

    void update(UUID publicId, SemesterRequest request);

    /**
     * Tự động đồng bộ, thêm mới học kỳ và kích hoạt theo chu kỳ năm học
     */
    void autoSyncSemesters();

    /**
     * Lấy cấu hình khung thời gian học kỳ chuẩn
     */
    SemesterConfigResponse getSemesterConfig();

    /**
     * Cập nhật cấu hình khung thời gian học kỳ (áp dụng làm chuẩn cho các năm học tiếp theo)
     */
    SemesterConfigResponse updateSemesterConfig(SemesterConfigRequest request);
}

