package com.example.tlu_gpms_system.common.utils.pdf_scanner;

/**
 * Kết quả AI đối chiếu tỷ lệ trùng lặp với số hệ thống (PDFBox, không dùng AI) đã đọc từ file báo cáo.
 * GVHD không tự nhập tỷ lệ: chỉ MATCHED mới nhận số đọc được, trạng thái khác yêu cầu chọn lại file.
 */
public enum ScoreCheckStatus {
    // Hệ thống đọc được tỷ lệ và AI đọc ra cùng con số -> FE tự điền vào ô tỷ lệ (chỉ đọc)
    MATCHED,
    // Hệ thống và AI đọc ra 2 con số khác nhau -> yêu cầu chọn lại file
    MISMATCHED,
    // Hệ thống đọc được nhưng AI lỗi / không đọc được -> yêu cầu chọn lại file
    AI_UNAVAILABLE,
    // Hệ thống không đọc được (PDF dạng ảnh scan) -> yêu cầu chọn lại file
    SYSTEM_UNREADABLE
}
