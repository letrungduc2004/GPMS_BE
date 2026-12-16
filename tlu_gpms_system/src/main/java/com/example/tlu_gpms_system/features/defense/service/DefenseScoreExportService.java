package com.example.tlu_gpms_system.features.defense.service;

import java.util.UUID;

/**
 * Xuất bảng điểm Hội đồng ra Excel theo mẫu "Kết quả đánh giá học phần tốt nghiệp"
 */
public interface DefenseScoreExportService {

    /**
     * File xuất ra: tên file gợi ý cho trình duyệt và nội dung .xlsx
     */
    record ExportFile(String fileName, byte[] content) {
    }

    /**
     * Người xem được bảng điểm Hội đồng (cùng quyền với API xem bảng điểm) mới xuất được file
     */
    ExportFile exportCouncilScoreBoard(UUID councilPublicId);
}
