package com.example.tlu_gpms_system.features.score_config.service;

import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.ScoreWeightConfigResponse;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Cấu hình trọng số 3 đầu điểm (Hướng dẫn / Phản biện / Hội đồng) theo khoảng học kỳ.
 * Vòng đời giống rubric: Nháp -> Áp dụng (Sắp áp dụng / Đang áp dụng / Hết áp dụng) -> Hủy áp dụng về Nháp.
 * Khoảng kỳ request / hộp thoại xem trước dùng chung DTO với rubric.
 */
public interface ScoreWeightConfigService {

    // ===================== API cho Trưởng ngành =====================

    List<ScoreWeightConfigResponse> getAll();

    ScoreWeightConfigResponse getDetail(UUID publicId);

    UUID create(ScoreWeightConfigCreationRequest request);

    void update(UUID publicId, ScoreWeightConfigUpdateRequest request);

    void delete(UUID publicId);

    EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId);

    EvaluationTemplateApplyPreviewResponse previewCancelApply(UUID publicId);

    void apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request);

    void changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request);

    void cancelApply(UUID publicId);

    // ===================== Dùng nội bộ cho feature khác (không gắn quyền) =====================

    /**
     * Cấu hình trọng số áp dụng cho học kỳ (đọc thường). Rỗng = kỳ chưa có cấu hình -> chưa có điểm Tổng kết.
     */
    Optional<ScoreWeightConfig> findEffective(Semester semester);

    /**
     * Giống findEffective nhưng khóa đọc mọi cấu hình (FOR SHARE) và luôn đọc bản mới nhất đã commit.
     * Dùng khi tính điểm Tổng kết lúc nộp phiếu, phải gọi TRƯỚC khi khóa dòng thesis_score
     * (thứ tự khóa: cấu hình trọng số -> thesis_score, giống thao tác áp dụng cấu hình).
     */
    Optional<ScoreWeightConfig> findEffectiveForScoring(Semester semester);
}
