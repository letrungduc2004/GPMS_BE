package com.example.tlu_gpms_system.features.semester.service;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.score_config.entity.enums.EvaluationType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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

    // ----- Dùng nội bộ cho feature khác (account), không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Lấy entity học kỳ theo publicId, không có -> SEMESTER_NOT_FOUND
     */
    Semester getSemesterEntity(UUID publicId);

    /**
     * Học kỳ hiện tại (chứa ngày hôm nay, hoặc đang ONGOING). Chỉ đọc, không tự đồng bộ như getCurrentSemester()
     */
    Optional<Semester> findCurrentSemesterEntity();

    Semester resolveSemesterEntity(String semesterIdStr);

    Semester saveSemesterEntity(Semester semester);

    List<Semester> findOngoingSemesterEntities();

    // ----- Dùng nội bộ cho feature score_config, không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Gán lại rubric loại type cho các học kỳ có start_date >= fromDate và chưa có phiếu chấm loại đó,
     * theo rubric có hiệu lực tại start_date của từng kỳ. Gọi sau khi Áp dụng / Đổi ngày / Hủy áp dụng rubric.
     * Phía score_config inject SemesterService bằng @Lazy vì SemesterServiceImpl đã phụ thuộc EvaluationTemplateService.
     */
    void reassignEvaluationTemplates(EvaluationType type, LocalDate fromDate);
}

