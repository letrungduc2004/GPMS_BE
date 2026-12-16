package com.example.tlu_gpms_system.common.utils.pdf_scanner;

/**
 * Kết quả kiểm tra sơ bộ file báo cáo trùng lặp (chỉ đọc file, không lưu gì).
 * Value object nội bộ, không trả thẳng ra API.
 *
 * report           Thông tin đọc được (ưu tiên kết quả hệ thống, hệ thống không đọc được thì lấy kết quả AI)
 * systemScore      Tỷ lệ hệ thống đọc bằng PDFBox (null nếu PDF dạng ảnh)
 * aiScore          Tỷ lệ AI đọc từ ảnh trang 1 (null nếu AI lỗi / không đọc được)
 * scoreCheckStatus Kết quả AI đối chiếu với số hệ thống
 */
public record PlagiarismPrecheckResult(
        PlagiarismReportDto report,
        StudentIdCheckStatus studentIdStatus,
        Double systemScore,
        Double aiScore,
        ScoreCheckStatus scoreCheckStatus
) {}
