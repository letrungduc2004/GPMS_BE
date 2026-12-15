package com.example.tlu_gpms_system.features.notification.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Loại nhắc hạn đã gửi (dùng cho bảng deadline_reminder_log để chống gửi trùng mỗi lần job chạy).
 * - Nhắc sinh viên: mỗi mốc chỉ nhắc 1 lần, gửi trước giờ kết thúc 48 tiếng.
 * - Nhắc giảng viên: mỗi giờ kết thúc (endDate) nhắc 1 lần, gửi trước giờ kết thúc 24 tiếng
 *   (gia hạn làm dời endDate thì được nhắc thêm 1 lần).
 */
@Getter
@RequiredArgsConstructor
public enum DeadlineReminderType {
    OUTLINE_SUBMISSION("Nhắc sinh viên nộp đề cương"),
    FINAL_REPORT_SUBMISSION("Nhắc sinh viên nộp báo cáo final"),
    OUTLINE_REVIEW("Nhắc giáo viên nhận xét duyệt đề cương"),
    FINAL_REPORT_REVIEW("Nhắc giáo viên hướng dẫn thẩm định báo cáo final");

    private final String description;
}
