package com.example.tlu_gpms_system.features.deadline.service;

import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;

/**
 * Service quản lý kế hoạch và mốc thời hạn (Deadline) đồ án tốt nghiệp.
 */
public interface SemesterDeadlineService {

    /**
     * Lấy danh sách toàn bộ các mốc thời hạn được gom nhóm theo 3 giai đoạn:
     * - Tự động nạp các mốc Chung (Giai đoạn 1 & 2, scope = GLOBAL)
     * - Tự động nạp các mốc Riêng theo ngành (Giai đoạn 3, scope = MAJOR_SPECIFIC)
     *
     * @param semesterIdStr ID hoặc publicId (UUID) của học kỳ
     * @param majorIdStr ID hoặc publicId (UUID) của chuyên ngành (tùy chọn)
     * @return DTO gom nhóm theo 3 giai đoạn (giaoNhanDeadlines, thucHienDeadlines, danhGiaDeadlines)
     */
    DeadlineGroupedResponse getDeadlines(String semesterIdStr, String majorIdStr);

    /**
     * Cập nhật hàng loạt (batch update) thời gian bắt đầu và kết thúc cho danh sách mốc thời hạn.
     *
     * @param request Payload chứa semesterId và danh sách mốc cần cập nhật
     */
    void batchUpdateDeadlines(DeadlineBatchUpdateRequest request);

    /**
     * Khởi tạo bộ mốc thời hạn cho học kỳ mới dựa trên các khuôn mẫu chuẩn (DeadlineTemplate).
     *
     * @param request Payload chứa semesterId của học kỳ mới
     */
    void initSemesterDeadlines(InitSemesterDeadlinesRequest request);
}

