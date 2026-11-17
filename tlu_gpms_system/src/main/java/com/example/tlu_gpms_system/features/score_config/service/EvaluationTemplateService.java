package com.example.tlu_gpms_system.features.score_config.service;

import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateEffectiveFromRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface EvaluationTemplateService {

    // ----- API cấu hình rubric (Trưởng ngành) -----

    /**
     * A1 - Danh sách rubric của một loại phiếu: Nháp ở đầu, sau đó ngày áp dụng giảm dần.
     */
    List<EvaluationTemplateSummaryResponse> getAll(EvaluationType type);

    /**
     * A2 - Chi tiết rubric: cây nhóm / tiêu chí + cờ thao tác.
     */
    EvaluationTemplateResponse getDetail(UUID publicId);

    /**
     * A3 - Tạo rubric Nháp trống, trả publicId để FE chuyển sang màn chi tiết.
     */
    UUID create(EvaluationTemplateCreationRequest request);

    /**
     * A4 - Nhân bản rubric (mọi trạng thái) thành rubric Nháp mới cùng loại, chép toàn bộ nhóm / tiêu chí.
     */
    UUID clone(UUID publicId);

    /**
     * A5 - Lưu tên + toàn bộ cây nhóm / tiêu chí. Chỉ khi Nháp hoặc Sắp áp dụng chưa có phiếu chấm.
     * Được lưu khi tổng trọng số chưa đủ 100% hoặc có nhóm trống (chỉ chặn khi Áp dụng).
     */
    void update(UUID publicId, EvaluationTemplateUpdateRequest request);

    /**
     * A6 - Xóa rubric Nháp cùng toàn bộ nhóm / tiêu chí.
     */
    void delete(UUID publicId);

    /**
     * A7 - Xem trước khi Áp dụng (rubric Nháp) hoặc Đổi ngày áp dụng (rubric Sắp áp dụng mới nhất):
     * rubric liền trước sẽ đóng ngày nào, bao nhiêu học kỳ chuyển sang rubric này, bao nhiêu học kỳ giữ rubric cũ.
     */
    EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, LocalDate effectiveFrom);

    /**
     * A8 - Áp dụng rubric Nháp từ ngày effectiveFrom: đóng rubric liền trước ở effectiveFrom - 1, gán lại học kỳ.
     */
    void apply(UUID publicId, EvaluationTemplateEffectiveFromRequest request);

    /**
     * A9 - Đổi ngày áp dụng của rubric Sắp áp dụng mới nhất, chưa có phiếu chấm.
     */
    void changeEffectiveFrom(UUID publicId, EvaluationTemplateEffectiveFromRequest request);

    /**
     * A10 - Hủy áp dụng rubric Sắp áp dụng mới nhất, chưa có phiếu chấm: quay về Nháp, mở lại rubric liền trước.
     */
    void cancelApply(UUID publicId);

    // ----- Dùng nội bộ cho feature khác (semester), không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Rubric loại type có hiệu lực tại ngày date (thường là start_date của học kỳ).
     * Rỗng nếu chưa có rubric nào áp dụng vào ngày đó.
     */
    Optional<EvaluationTemplate> findEffectiveTemplate(EvaluationType type, LocalDate date);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. Đã có thì không được đổi rubric loại đó của học kỳ.
     */
    boolean hasSheets(Long semesterId, EvaluationType type);

    /**
     * Lấy entity rubric theo publicId, không có -> EVALUATION_TEMPLATE_NOT_FOUND. Dùng cho B2 (gán tay rubric cho học kỳ).
     */
    EvaluationTemplate getTemplateEntity(UUID publicId);

    /**
     * Trạng thái hiển thị của rubric tính theo ngày hôm nay (Nháp / Sắp áp dụng / Đang áp dụng / Hết áp dụng).
     */
    TemplateDisplayStatus resolveDisplayStatus(EvaluationTemplate template);

    // ----- Dùng nội bộ cho feature grade_capstone (chấm điểm), không gắn quyền -----

    /**
     * Tiêu chí của rubric (kèm nhóm), sắp theo thứ tự nhóm rồi thứ tự tiêu chí. Dùng để dựng phiếu chấm.
     */
    List<EvaluationCriteria> getCriteriaOfTemplate(Long templateId);

    /**
     * Số tiêu chí của từng rubric (key = templateId). Rubric không có tiêu chí không có trong map.
     */
    Map<Long, Integer> countCriteriaByTemplateIds(Collection<Long> templateIds);
}
