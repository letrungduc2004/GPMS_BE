package com.example.tlu_gpms_system.features.grade_capstone.enums;

/**
 * Lý do không chấm / không sửa được phiếu. Thứ tự khai báo là thứ tự ưu tiên khi có nhiều lý do cùng lúc.
 */
public enum GradingReadonlyReason {
    SUBMITTED,               // Phiếu đã nộp, chỉ xem
    TOPIC_DISQUALIFIED,      // Đề tài đã bị đình chỉ
    TOPIC_CANCELLED,         // Đề tài đã bị hủy
    TOPIC_NOT_READY,         // Đề tài chưa được duyệt báo cáo (hoặc đã qua giai đoạn chấm hướng dẫn)
    DEADLINE_NOT_CONFIGURED, // Học kỳ chưa thiết lập hạn chấm
    DEADLINE_NOT_OPEN,       // Chưa đến thời gian chấm
    DEADLINE_EXPIRED,        // Đã hết thời gian chấm
    TEMPLATE_NOT_ASSIGNED    // Học kỳ chưa có rubric hướng dẫn
}
